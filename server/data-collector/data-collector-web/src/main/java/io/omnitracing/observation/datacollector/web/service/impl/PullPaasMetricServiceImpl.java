package io.omnitracing.observation.datacollector.web.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import io.omnitracing.common.base.exception.BusinessException;
import io.omnitracing.common.util.DateUtil;
import io.omnitracing.common.util.JsonUtils;
import io.omnitracing.observation.datacollector.dto.ExtraDimensionConfig;
import io.omnitracing.observation.datacollector.enums.PaasTypeEnum;
import io.omnitracing.observation.datacollector.web.common.cons.KafkaTopicConstants;
import io.omnitracing.observation.datacollector.web.common.enums.CacheKey;
import io.omnitracing.observation.datacollector.web.common.enums.WebRequestContextEnum;
import io.omnitracing.observation.datacollector.web.config.WebRequestContext;
import io.omnitracing.observation.datacollector.web.dto.PullPaasMetricRetryDTO;
import io.omnitracing.observation.datacollector.web.dto.report.PaasReportMetric;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.GetMonitorDataReq;
import io.omnitracing.observation.datacollector.web.model.PaasAppKeyPO;
import io.omnitracing.observation.datacollector.web.model.PaasInstancePO;
import io.omnitracing.observation.datacollector.web.model.PaasMetricPO;
import io.omnitracing.observation.datacollector.web.service.PaasAppKeyService;
import io.omnitracing.observation.datacollector.web.service.PaasInstanceService;
import io.omnitracing.observation.datacollector.web.service.PaasMetricService;
import io.omnitracing.observation.datacollector.web.service.PullPaasMetricService;
import io.omnitracing.observation.datacollector.web.service.TencentcloudService;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.monitor.v20180724.models.DataPoint;
import com.tencentcloudapi.monitor.v20180724.models.Dimension;
import com.tencentcloudapi.monitor.v20180724.models.GetMonitorDataResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.ListUtils;
import org.apache.commons.lang3.StringUtils;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.concurrent.CustomizableThreadFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

/**
 * @create 2025/4/23 16:27
 */
@Service
@Slf4j
public class PullPaasMetricServiceImpl implements PullPaasMetricService {

    @Autowired
    private PaasInstanceService paasInstanceService;

    @Autowired
    private TencentcloudService tencentcloudService;

    @Autowired
    private PaasMetricService paasMetricService;

    /**
     * 拉取消息条数
     */
    @Value("${paas.metric.pull.job.limit:10}")
    private Integer limit;

    /**
     * 分批推送到kafak的条数
     */
    @Value("${paas.metric.push.kafka.count:20}")
    private Integer pushKafkaCount;

    @Autowired
    private RedissonClient redisson;

    @Autowired
    private KafkaTemplate kafkaTemplate;

    @Autowired
    private PaasAppKeyService paasAppKeyService;

    private final int pullParallelism;
    private final ExecutorService pullExecutor;

    public PullPaasMetricServiceImpl(@Value("${paas.metric.pull.job.parallelism:1}") int pullParallelism) {
        this.pullParallelism = Math.max(1, pullParallelism);
        this.pullExecutor = this.pullParallelism > 1
                ? Executors.newFixedThreadPool(this.pullParallelism, new CustomizableThreadFactory("Paas-Metric-Pull-"))
                : null;
    }

    @PreDestroy
    void shutdownPullExecutor() {
        if (pullExecutor != null) {
            pullExecutor.shutdown();
        }
    }

    @Override
    public void pullPaasMetric(PullPaasMetricRetryDTO retryDTO) {
        long taskId = retryDTO.getTaskId();
        int shardIndex = retryDTO.getShardIndex();
        int shardTotal = retryDTO.getShardTotal();
        Date startTime = retryDTO.getStartTime();
        Date endTime = retryDTO.getEndTime();
        RLock lock = redisson.getLock(CacheKey.PAAS_METRIC_DATA_PULL_LOCK.format(String.valueOf(taskId), String.valueOf(shardIndex), String.valueOf(shardTotal)));
        lock.lock();
        try {
            log.info("pullMetricData, shardIndex:{}, shardTotal:{}, startTime:{}, endTime:{}", shardIndex, shardTotal, startTime, endTime);
            // 处理任务
            this.dealPull(shardIndex, shardTotal, startTime, endTime);
        } catch (Exception e) {
            log.info("pullMetricData error e", e);
            throw e;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Boolean retryPullPaasMetric(String bizId, PullPaasMetricRetryDTO retryDTO) {
        log.info("retryPullPaasMetric, taskId:{}, shardIndex:{}, shardTotal:{}", retryDTO.getTaskId(), retryDTO.getShardIndex(), retryDTO.getShardTotal());
        this.pullPaasMetric(retryDTO);
        return true;
    }

    private void dealPull(int shardIndex, int shardTotal, Date startTime, Date endTime) {
        // 1、查询所有的指标信息,分片拉取
        List<PaasMetricPO> paasMetricList = paasMetricService.listBySharding(shardTotal, shardIndex);
        if (CollectionUtils.isEmpty(paasMetricList)) {
            log.info("paasMetricList is empty, shardIndex:{}, shardTotal:{} ", shardIndex, shardTotal);
            return;
        }
        // 2、查询所有的实例，这里信息应该不会太多，一次性捞取
        List<PaasInstancePO> instanceList = paasInstanceService.listAll();
        if (CollectionUtils.isEmpty(instanceList)) {
            log.info("list is empty, shardIndex:{}, shardTotal:{} ", shardIndex, shardTotal);
            return;
        }
        // 通过类型分组实例,因为腾讯云指标查询通过类型查询对应的指标
        Map<String, List<PaasInstancePO>> instanceMapByType = instanceList.stream().collect(Collectors.groupingBy(PaasInstancePO::getType));
        List<PaasReportMetric> metricDataList = collectMetrics(paasMetricList, instanceMapByType, startTime, endTime);
        if (CollectionUtils.isNotEmpty(metricDataList)) {
            // 聚合分批推送到kafak
            List<List<PaasReportMetric>> subs = ListUtils.partition(metricDataList, pushKafkaCount);
            for (List<PaasReportMetric> sub : subs) {
                // kafka异步写入可观测
                kafkaTemplate.send(KafkaTopicConstants.PAAS_METRIC_KAFKA_TOPIC, JsonUtils.toString(sub));
            }
        }
    }

    private List<PaasReportMetric> collectMetrics(List<PaasMetricPO> metrics,
                                                  Map<String, List<PaasInstancePO>> instancesByType,
                                                  Date startTime, Date endTime) {
        List<PaasReportMetric> results = new ArrayList<>();
        // Redo 的数据库事务绑定在调用线程。
        if (pullExecutor == null || TransactionSynchronizationManager.isActualTransactionActive()) {
            for (PaasMetricPO metric : metrics) {
                results.addAll(collectMetric(metric, instancesByType.get(metric.getPaasType()), startTime, endTime));
            }
            return results;
        }

        Object request = WebRequestContext.get(WebRequestContextEnum.COMMON_REQUEST);
        ExecutorCompletionService<List<PaasReportMetric>> completion = new ExecutorCompletionService<>(pullExecutor);
        List<Future<List<PaasReportMetric>>> submitted = new ArrayList<>(metrics.size());
        Iterator<PaasMetricPO> remaining = metrics.iterator();
        int inFlight = 0;
        ExecutionException firstFailure = null;
        try {
            // 任意指标完成后补上下一项，最多同时提交配置的并发数。
            while (inFlight > 0 || (firstFailure == null && remaining.hasNext())) {
                while (inFlight < pullParallelism && firstFailure == null && remaining.hasNext()) {
                    PaasMetricPO metric = remaining.next();
                    List<PaasInstancePO> instances = instancesByType.get(metric.getPaasType());
                    submitted.add(completion.submit(() -> {
                        WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, request);
                        try {
                            return collectMetric(metric, instances, startTime, endTime);
                        } finally {
                            WebRequestContext.clear();
                        }
                    }));
                    inFlight++;
                }
                Future<List<PaasReportMetric>> finished = completion.take();
                do {
                    inFlight--;
                    try {
                        finished.get();
                    } catch (ExecutionException e) {
                        if (firstFailure == null) {
                            firstFailure = e;
                        }
                    }
                    finished = completion.poll();
                } while (finished != null);
            }
            if (firstFailure != null) {
                throw firstFailure;
            }
            // 完成顺序可变，Kafka 批次仍按原指标顺序组装。
            for (Future<List<PaasReportMetric>> future : submitted) {
                results.addAll(future.get());
            }
            return results;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("PaaS metric pull interrupted", e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw new IllegalStateException("PaaS metric pull failed", cause);
        } finally {
            if (inFlight > 0) {
                submitted.forEach(future -> future.cancel(true));
            }
        }
    }

    private List<PaasReportMetric> collectMetric(PaasMetricPO metric, List<PaasInstancePO> instances,
                                                Date startTime, Date endTime) {
        List<PaasReportMetric> results = new ArrayList<>();
        if (CollectionUtils.isEmpty(instances)) {
            return results;
        }

        Set<String> successfulInstanceIds = new HashSet<>();
        Map<String, List<PaasInstancePO>> instancesByCredential = instances.stream()
                .collect(Collectors.groupingBy(instance -> String.format("%s_%s", instance.getSecretId(), instance.getSecretKey())));
        for (List<PaasInstancePO> candidates : instancesByCredential.values()) {
            // 同一个指标的重复实例沿用原有凭据回退顺序。
            List<PaasInstancePO> remaining = candidates.stream()
                    .filter(instance -> !successfulInstanceIds.contains(instance.getInstanceId()))
                    .collect(Collectors.toList());
            Map<String, List<PaasInstancePO>> instancesByRegion = remaining.stream()
                    .collect(Collectors.groupingBy(PaasInstancePO::getRegion));
            for (List<PaasInstancePO> regionInstances : instancesByRegion.values()) {
                results.addAll(queryMetric(metric, regionInstances, successfulInstanceIds, startTime, endTime));
            }
        }
        return results;
    }

    /**
     * 组装条件，查询指标
     *
     * @param paasMetric
     * @param instanceListByGroup
     */
    private List<PaasReportMetric> queryMetric(PaasMetricPO paasMetric, List<PaasInstancePO> instanceListByGroup,
                                               Set<String> successPullMetricPaasIdSet, Date startTime, Date endTime) {
        List<PaasReportMetric> metricDataList = new ArrayList<>();
        if (CollectionUtils.isEmpty(instanceListByGroup)) {
            return metricDataList;
        }
        boolean pgsql = PaasTypeEnum.PGSQL.getCode().equals(paasMetric.getPaasType());
        Map<String, PaasInstancePO> paasInstanceMap = instanceListByGroup.stream().collect(Collectors.toMap(PaasInstancePO::getInstanceId, o -> o, (o1, o2) -> o1));
        List<List<Dimension>> instancesDimensionList = new ArrayList<>();
        for (int i = 0; i < instanceListByGroup.size(); i++) {
            PaasInstancePO paasInstance = instanceListByGroup.get(i);
            // 填入查询的实例
            PaasTypeEnum passInstanceNameEnum = PaasTypeEnum.getByCode(paasInstance.getType());
            if (passInstanceNameEnum == null) {
                log.error("PaasMetricDataPullJob unknown instance :{}", paasInstance);
                continue;
            }
            // 优先使用数据库配置的额外维度，若为空则走老逻辑兼容
            List<Dimension> dimensions = this.buildExtraDimensions(paasMetric.getExtraDimensions(), paasInstance);
            if (CollectionUtils.isEmpty(dimensions)) {
                log.error("buildExtraDimensions fail, metricId:{}, instanceId:{}", paasMetric.getId(), paasInstance.getInstanceId());
                continue;
            }
            instancesDimensionList.add(dimensions);

            // 满足条件十条 或者 最后的数据，则调用腾讯的接口查询
            if ((limit == 1) || (limit > 1 && i > 0 && i % limit == 0) || (i == instanceListByGroup.size() - 1)) {
                // 拼接参数，调用腾讯云接口查询
                Set<String> batchSuccessIds = pgsql ? new HashSet<>() : successPullMetricPaasIdSet;
                List<PaasReportMetric> paasReportMetricList = pullMetriData(paasMetric, paasInstance, paasInstanceMap,
                        instancesDimensionList, startTime, endTime, batchSuccessIds, pgsql);
                if (pgsql) {
                    successPullMetricPaasIdSet.addAll(batchSuccessIds);
                }
                if (CollectionUtils.isNotEmpty(paasReportMetricList)) {
                    metricDataList.addAll(paasReportMetricList);
                }
                // 清空实例
                instancesDimensionList = new ArrayList<>();
            }
        }
        return metricDataList;
    }

    /**
     * 调用腾讯接口查询数据，并将数据写到可观测
     *
     * @param paasMetric
     * @param paasInstanceMap
     * @param instancesDimensionList
     * @return
     */
    private List<PaasReportMetric> pullMetriData(PaasMetricPO paasMetric, PaasInstancePO firstPaasInstance,
                                                Map<String, PaasInstancePO> paasInstanceMap,
                                                List<List<Dimension>> instancesDimensionList, Date startTime, Date endTime,
                                                Set<String> successPullMetricPaasIdSet, boolean pgsql) {
        List<PaasReportMetric> metricDataList = new ArrayList<>();

        // 取个默认的实例，填充实例的类型等基础信息
        String region = firstPaasInstance.getRegion();
        String secretId = firstPaasInstance.getSecretId();
        String secretKey = firstPaasInstance.getSecretKey();
        PaasAppKeyPO paasAppKey = paasAppKeyService.queryDefaultAppKey(secretId);
        if (pgsql && (paasAppKey == null || StringUtils.isBlank(paasAppKey.getEndpoint()))) {
            throw new IllegalStateException("PGSQL monitor app key or endpoint missing for metric id "
                    + paasMetric.getId() + " in " + region);
        }
        GetMonitorDataReq req = new GetMonitorDataReq()
                // 开始时间
                .setStartTime(DateUtil.formatDate(startTime))
                // 结束时间
                .setEndTime(DateUtil.formatDate(endTime))
                .setPeriod(paasMetric.getPeriod())
                .setNamespace(paasMetric.getNamespace())
                .setRegion(region)
                .setMetricName(paasMetric.getMetricName())
                .setDimensions(instancesDimensionList);
        // 查询监控数据
        log.info("query metric data, request:{}", JsonUtils.toString(req));
        GetMonitorDataResponse monitorData;
        try {
            monitorData = tencentcloudService.getMonitorData(secretId, secretKey, req, paasAppKey.getEndpoint());
        } catch (BusinessException e) {
            if (!pgsql || !(e.getCause() instanceof TencentCloudSDKException)) {
                throw e;
            }
            TencentCloudSDKException sdkError = (TencentCloudSDKException) e.getCause();
            log.error("PGSQL metric pull partial failure, metricId={}, metricName={}, region={}, "
                            + "errorCode={}, requestId={}, startTime:{}, endTime:{}",
                    paasMetric.getId(), paasMetric.getMetricName(), region, sdkError.getErrorCode(),
                    sdkError.getRequestId(), startTime, endTime);
            return metricDataList;
        }
        if (monitorData == null) {
            if (pgsql) {
                throw new IllegalStateException("PGSQL monitor request returned no response for metric id "
                        + paasMetric.getId() + " in " + region);
            }
            return metricDataList;
        }
        DataPoint[] dataPoints = monitorData.getDataPoints();
        // 基础数据
        PaasReportMetric baseModel = new PaasReportMetric()
                .setPeriod(paasMetric.getPeriod())
                .setNamespace(paasMetric.getNamespace())
                .setInstanceType(paasMetric.getPaasType())
                .setRegion(region)
                .setMetricName(paasMetric.getMetricName())
                .setUnit(paasMetric.getUnit());
        // 生成数据
        for (DataPoint dataPoint : dataPoints) {
            Long[] timestamps = dataPoint.getTimestamps();
            Float[] values = dataPoint.getValues();
            if (timestamps == null || timestamps.length == 0) {
                continue;
            }
            // 记录已经拉取的实例ID
            String instanceId = dataPoint.getDimensions()[0].getValue();
            successPullMetricPaasIdSet.add(instanceId);
            for (int i = 0; i < timestamps.length; i++) {
                Long timestamp = timestamps[i];
                Float value = values[i];
                PaasReportMetric paasMetricData = new PaasReportMetric();
                BeanUtils.copyProperties(baseModel, paasMetricData);
                // 实例ID
                PaasInstancePO paasInstance = paasInstanceMap.get(instanceId);
                paasMetricData.setTimestamps(timestamp)
                        .setValue(value)
                        .setIp(paasInstance.getIp())
                        .setPort(paasInstance.getPort())
                        .setInstanceId(instanceId)
                        .setInstanceName(paasInstance.getName())
                        .setEnv(paasInstance.getEnv())
                        .setTeamGroup(paasInstance.getTeamGroup());
                metricDataList.add(paasMetricData);
            }
        }
        return metricDataList;
    }

    /**
     * 根据数据库配置的extraDimensions构建额外维度
     *
     * @param extraDimensionsJson 额外维度JSON配置
     * @param paasInstance        实例信息，用于占位符替换
     * @return 是否成功构建了额外维度（false表示未配置，需走老逻辑）
     */
    private List<Dimension> buildExtraDimensions(String extraDimensionsJson, PaasInstancePO paasInstance) {
        List<Dimension> dimensions = new ArrayList<>();
        if (StringUtils.isBlank(extraDimensionsJson)) {
            return dimensions;
        }
        try {
            List<ExtraDimensionConfig> configList = JsonUtils.toList(extraDimensionsJson, ExtraDimensionConfig.class);
            if (CollectionUtils.isEmpty(configList)) {
                return dimensions;
            }
            for (ExtraDimensionConfig config : configList) {
                Dimension dimension = new Dimension();
                dimension.setName(config.getName());
                // 将模板中的占位符替换为实际值
                String value = resolvePlaceholders(config.getValueTemplate(), paasInstance);
                dimension.setValue(value);
                dimensions.add(dimension);
            }
            return dimensions;
        } catch (Exception e) {
            log.error("解析extraDimensions失败, extraDimensionsJson:{}", extraDimensionsJson, e);
            return dimensions;
        }
    }

    /**
     * 解析valueTemplate中的占位符，支持${fieldName}格式
     * 可用占位符：instanceId、name、region、ip、port、type、env、teamGroup、groupId
     * 以及extraData(JSON)中的自定义字段
     *
     * @param template     模板字符串
     * @param paasInstance 实例信息
     * @return 替换占位符后的字符串
     */
    private String resolvePlaceholders(String template, PaasInstancePO paasInstance) {
        if (StringUtils.isBlank(template)) {
            return template;
        }
        Map<String, String> valueMap = new HashMap<>();
        valueMap.put("instanceId", paasInstance.getInstanceId());
        valueMap.put("name", paasInstance.getName());
        valueMap.put("region", paasInstance.getRegion());
        valueMap.put("ip", paasInstance.getIp());
        valueMap.put("port", paasInstance.getPort() != null ? String.valueOf(paasInstance.getPort()) : "");
        valueMap.put("type", paasInstance.getType());
        valueMap.put("env", paasInstance.getEnv());
        valueMap.put("teamGroup", paasInstance.getTeamGroup());
        valueMap.put("groupId", paasInstance.getGroupId() != null ? String.valueOf(paasInstance.getGroupId()) : "");

        // 从extraData(JSON)中解析额外字段
        if (StringUtils.isNotBlank(paasInstance.getExtraData())) {
            try {
                JSONObject extraData = JSON.parseObject(paasInstance.getExtraData());
                for (Map.Entry<String, Object> entry : extraData.entrySet()) {
                    valueMap.put(entry.getKey(), entry.getValue() != null ? String.valueOf(entry.getValue()) : "");
                }
            } catch (Exception e) {
                log.warn("解析extraData失败, extraData:{}", paasInstance.getExtraData(), e);
            }
        }

        for (Map.Entry<String, String> entry : valueMap.entrySet()) {
            String placeholder = "${" + entry.getKey() + "}";
            String val = entry.getValue() != null ? entry.getValue() : "";
            template = template.replace(placeholder, val);
        }
        return template;
    }
}
