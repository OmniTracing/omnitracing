package io.omnitracing.observation.observequeryservice.model.metric;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * observe-data-serve 指标时序查询响应模型
 * 接口: POST /v1/api_server/query_range
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class MetricSeriesResult extends ObserveBaseResponse<MetricSeriesData> {

}
