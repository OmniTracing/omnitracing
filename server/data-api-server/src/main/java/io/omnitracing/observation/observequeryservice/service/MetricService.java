package io.omnitracing.observation.observequeryservice.service;

import io.omnitracing.observation.observequeryservice.client.MetricClient;
import io.omnitracing.observation.observequeryservice.client.NightingaleClient;
import io.omnitracing.observation.observequeryservice.exception.ServiceException;
import io.omnitracing.observation.observequeryservice.model.metric.LabelValuesRequest;
import io.omnitracing.observation.observequeryservice.model.metric.LabelValuesResult;
import io.omnitracing.observation.observequeryservice.model.metric.MetricGroup;
import io.omnitracing.observation.observequeryservice.model.metric.MetricGroupData;
import io.omnitracing.observation.observequeryservice.model.metric.MetricGroupResult;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesData;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesQueryRequest;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesResult;
import io.omnitracing.observation.observequeryservice.model.metric.ObserveBaseResponse;
import io.omnitracing.observation.observequeryservice.model.metric.ReportedLabelResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class MetricService {

    private final MetricClient metricClient;
    private final NightingaleClient nightingaleClient;

    /**
     * 每页拉取的最大数量
     */
    private static final int PAGE_SIZE = 100;

    /**
     * 查询指标上报的 label 列表
     *
     * @param targetId   目标ID，可为空
     * @param metricKeys 指标key数组，多个用逗号隔开
     * @return 上报的 label 列表（仅返回 data 部分）
     */
    public Map<String, List<String>> queryReportedLabels(String targetId, String metricKeys) {
        log.info("查询指标上报label: targetId={}, metricKeys={}", targetId, metricKeys);
        ReportedLabelResult result = metricClient.queryReportedLabels(targetId, metricKeys);
        checkObserveResponse(result, "查询指标上报label");
        return result.getData();
    }

    /**
     * 查询指标 label 的值列表
     *
     * @param request 包含 targetId、metricKeys、labels
     * @return label 值列表（仅返回 data 部分）
     */
    public Map<String, List<String>> queryLabelValues(LabelValuesRequest request) {
        log.info("查询指标label值: targetId={}, metricKeys={}, labels={}",
                request.getTargetId(), request.getMetricKeys(), request.getLabels());
        LabelValuesResult result = metricClient.queryLabelValues(request);
        checkObserveResponse(result, "查询指标label值");
        return result.getData();
    }

    /**
     * 查询指标时序数据（observe-data-serve 接口）
     *
     * @param request 包含时间范围、指标组ID、指标ID、命名空间、步长、分组、标签过滤等
     * @return 指标时序数据（仅返回 data 部分）
     */
    public MetricSeriesData queryMetricSeries(MetricSeriesQueryRequest request) {
        log.info("查询指标时序数据: metricGroupId={}, metricId={}, namespace={}, startTime={}, endTime={}, step={}",
                request.getMetricGroupId(), request.getMetricId(), request.getNamespace(),
                request.getStartTime(), request.getEndTime(), request.getStep());
        MetricSeriesResult result = metricClient.queryMetricSeries(request);
        checkObserveResponse(result, "查询指标时序数据");
        return result.getData();
    }

    /**
     * 全量拉取指标组列表（自动翻页）
     */
    public MetricGroupResult listAllMetricGroups(String targetId, String source) {
        return listAllMetricGroups(targetId, source, null);
    }

    /**
     * 全量拉取指标组列表（支持 category 过滤与自动翻页）
     */
    public MetricGroupResult listAllMetricGroups(String targetId, String source, String category) {
        log.info("全量拉取指标组列表: targetId={}, source={}, category={}", targetId, source, category);

        List<MetricGroup> allGroups = new ArrayList<>();
        int current = 1;
        int total;

        do {
            MetricGroupResult pageResult = nightingaleClient.listMetricGroups(targetId, source, category, current, PAGE_SIZE);
            if (pageResult == null || pageResult.getDat() == null || pageResult.getDat().getList() == null) {
                log.warn("拉取指标组列表返回为空, current={}", current);
                break;
            }
            allGroups.addAll(pageResult.getDat().getList());
            total = pageResult.getDat().getTotal();
            log.info("拉取指标组列表第{}页, 本页{}条, 累计{}条, 总共{}条",
                    current, pageResult.getDat().getList().size(), allGroups.size(), total);
            current++;
        } while (allGroups.size() < total);

        // 组装完整结果
        MetricGroupData data = new MetricGroupData();
        data.setList(allGroups);
        data.setTotal(allGroups.size());

        MetricGroupResult result = new MetricGroupResult();
        result.setDat(data);
        result.setErr("");
        return result;
    }

    /**
     * 校验 observe-data-serve 接口返回结果，code 不等于 "0" 时记录错误日志并抛出异常
     *
     * @param response  observe 接口返回的响应对象
     * @param operation 操作描述，用于日志输出
     */
    private void checkObserveResponse(ObserveBaseResponse<?> response, String operation) {
        if (response == null) {
            log.error("{}失败: observe-data-serve 返回为空", operation);
            throw new ServiceException(500, operation + "失败: observe-data-serve 返回为空");
        }
        if (!response.isOk()) {
            log.error("{}失败: code={}, message={}, traceId={}",
                    operation, response.getCode(), response.getMessage(), response.getTraceId());
            throw new ServiceException(500, operation + "失败: " + response.getMessage());
        }
    }
}
