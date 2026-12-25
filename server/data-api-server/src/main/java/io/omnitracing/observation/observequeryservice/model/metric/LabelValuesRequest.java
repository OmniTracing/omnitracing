package io.omnitracing.observation.observequeryservice.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 查询 label 值的请求模型
 * 接口: POST /v1/api_server/label_values
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabelValuesRequest {

    @JsonProperty("target_id")
    private String targetId;

    @JsonProperty("metric_keys")
    private List<String> metricKeys;

    private List<String> labels;
}
