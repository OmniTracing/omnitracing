package io.omnitracing.observation.observequeryservice.client;

import io.omnitracing.observation.observequeryservice.model.metric.LabelValuesRequest;
import io.omnitracing.observation.observequeryservice.model.metric.LabelValuesResult;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesQueryRequest;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesResult;
import io.omnitracing.observation.observequeryservice.model.metric.ReportedLabelResult;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 指标数据客户端，使用 RestTemplate 调用 observe-data-serve 接口
 */
@Component
public class MetricClient {

    private final RestTemplate restTemplate;

    public MetricClient(@Qualifier("observeRestTemplate") RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * 查询指标上报的 label 列表
     *
     * @param targetId   目标ID，可为空
     * @param metricKeys 指标key字符串，多个用逗号隔开
     * @return 上报的 label 列表
     */
    public ReportedLabelResult queryReportedLabels(String targetId, String metricKeys) {
        String url = UriComponentsBuilder.fromPath("/v1/api_server/reported_label")
                .queryParam("target_id", targetId)
                .queryParam("metric_keys", metricKeys)
                .toUriString();
        return restTemplate.getForObject(url, ReportedLabelResult.class);
    }

    /**
     * 查询指标 label 的值列表
     *
     * @param request 包含 targetId、metricKeys、labels
     * @return label 值列表，key 为 label 名称，value 为值数组
     */
    public LabelValuesResult queryLabelValues(LabelValuesRequest request) {
        return restTemplate.postForObject("/v1/api_server/label_values", request, LabelValuesResult.class);
    }

    /**
     * 查询指标时序数据
     *
     * @param request 包含时间范围、指标组ID、指标ID、命名空间、步长、分组、标签过滤等
     * @return 指标时序数据
     */
    public MetricSeriesResult queryMetricSeries(MetricSeriesQueryRequest request) {
        return restTemplate.postForObject("/v1/api_server/query_metric_data", request, MetricSeriesResult.class);
    }
}
