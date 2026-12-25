package io.omnitracing.observation.datacollector.web.service.impl;

import io.omnitracing.observation.datacollector.web.common.cons.MetricConstants;
import io.omnitracing.observation.datacollector.web.config.CollectorConfig;
import io.omnitracing.observation.datacollector.web.dto.report.PaasReportMetric;
import io.omnitracing.observation.datacollector.web.service.MetricReport;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.redisson.api.RBatch;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static io.omnitracing.observation.datacollector.web.common.enums.CacheKey.PAAS_METRIC_DISTINCT_KEY;

@Service
@Slf4j
public class MetricReportImpl implements MetricReport {

    /**
     * 指标名
     */
    private static final String INSTRUMENTATION_SCOPE_NAME = "paas_metric_gauge_%s_%s";

    @Value("${metric.prometiesWriteUrl:http://localhost:8429/api/v1/import/prometheus}")
    private String prometiesWriteUrl;

    @Value("#{'${metric.pushgw.successStatusCode:200,204}'.split(',')}")
    private List<Integer> successStatusCodeList;

    @Autowired
    private RedissonClient redisson;

    /**
     * 指标写入去重
     * 单位: 秒
     */
    @Value("${paas.metric.expireTime:300}")
    private Integer expireTime;

    @Autowired
    private CollectorConfig collectorConfig;

    @Override
    @Async("asyncTaskExecutor")
    public void reportPaasMetric(List<PaasReportMetric> metrics) {
        if (StringUtils.isBlank(prometiesWriteUrl)) {
            log.info("prometiesWriteUrl is empty");
            return;
        }
        if (CollectionUtils.isEmpty(metrics)) {
            log.info("metric is empty, skip");
            return;
        }
        List<String> list = new ArrayList<>();
        String[] redisKeyList = metrics.stream().map(metric -> PAAS_METRIC_DISTINCT_KEY.format(metric.getInstanceId(), metric.getMetricName(), String.valueOf(metric.getTimestamps()))).toArray(String[]::new);
        Map<String, Boolean> map = redisson.getBuckets().get(redisKeyList);
        Map<String, Boolean> redisKeyMap = new HashMap<>();
        for (PaasReportMetric metric : metrics) {
            // 指标去重
            String redisKey = PAAS_METRIC_DISTINCT_KEY.format(metric.getInstanceId(), metric.getMetricName(), String.valueOf(metric.getTimestamps()));
            Boolean isExist = map.get(redisKey);
            if (isExist != null && isExist) {
//                log.info("report metric is ignored, reportMetric: {}", metric);
                continue;
            }
            redisKeyMap.put(redisKey, Boolean.TRUE);
            List<String> labels = new ArrayList<>();
            String ip = StringUtils.isNotBlank(metric.getIp()) ? metric.getIp() : "";
            int port = metric.getPort() != null ? metric.getPort() : 0;
            // 指标名
            String name = String.format(INSTRUMENTATION_SCOPE_NAME, metric.getInstanceType(), metric.getMetricName());
            //必须要有 metric_name
            labels.add(String.format("%s=\"%s\"", MetricConstants.PAAS_REGION, metric.getRegion()));
            labels.add(String.format("%s=\"%s\"", MetricConstants.PAAS_INSTANCE_TYPE, metric.getInstanceType()));
            labels.add(String.format("%s=\"%s\"", MetricConstants.PAAS_INSTANCE_ID, metric.getInstanceId()));
            labels.add(String.format("%s=\"%s\"", MetricConstants.PAAS_NAMESPACE, metric.getNamespace()));
            labels.add(String.format("%s=\"%s\"", MetricConstants.PAAS_METRIC_NAME, metric.getMetricName()));
            labels.add(String.format("%s=\"%s\"", MetricConstants.PAAS_IP, ip));
            labels.add(String.format("%s=\"%s\"", MetricConstants.PAAS_PORT, port));
            labels.add(String.format("%s=\"%s\"", MetricConstants.SERVICE_NAMESPACE, collectorConfig.getNamespace()));
            labels.add(String.format("%s=\"%s\"", MetricConstants.INSTANCE_NAME, metric.getInstanceName()));
            labels.add(String.format("%s=\"%s\"", MetricConstants.ENV_TYPE, metric.getEnv()));
            labels.add(String.format("%s=\"%s\"", MetricConstants.TEAM_GROUP, metric.getTeamGroup()));
            // 构造指标
            list.add(String.format("%s{%s} %s %s", name, StringUtils.join(labels, ","), metric.getValue(), metric.getTimestamps()));
        }
        if (CollectionUtils.isEmpty(list)) {
            log.info("report metric is null, reportMetric");
            return;
        }
        HttpPost httpPost = new HttpPost(prometiesWriteUrl);
        httpPost.setHeader("Content-Type", "text/plain; version=0.0.4; charset=utf-8");
        String str = StringUtils.join(list, "\n");
        httpPost.setEntity(new StringEntity(str, "UTF-8"));

        // 重试逻辑
        int maxRetries = 3;
        IOException lastException = null;
        CloseableHttpClient httpClient = HttpClients.createDefault();
        for (int i = 0; i < maxRetries; i++) {
            try {
                CloseableHttpResponse response = httpClient.execute(httpPost);
                log.info("reportPaasMetric str={}, response: {}", str, response);
                int statusCode = response.getStatusLine().getStatusCode();
                // 插入成功，记录到Redis
                if (successStatusCodeList.contains(statusCode)) {
                    RBatch batch = redisson.createBatch();
                    redisKeyMap.forEach((key, value) -> batch.getBucket(key).setAsync(value, expireTime, TimeUnit.SECONDS));
                    batch.execute();
                    // 成功后跳出循环
                    return;
                }
            } catch (IOException e) {
                lastException = e;
                log.warn("reportPaasMetric failed, attempt {}/{}, str: {}", i + 1, maxRetries, str, e);
            }
        }
        // 所有重试都失败后抛出异常
        log.error("reportPaasMetric failed after {} retries, str: {}", maxRetries, str, lastException);
        throw new RuntimeException(lastException);
    }
}
