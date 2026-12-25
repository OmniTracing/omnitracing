package io.omnitracing.observation.observequeryservice.model.metric;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 夜莺指标组列表接口响应模型
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricGroupResult {

    private MetricGroupData dat;
    private String err;
}