package io.omnitracing.observation.observequeryservice.model.log;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * /v1/api_server/log/field_values 接口 data 字段
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class LogFieldValuesData {

    private List<FieldValueItem> values;

    @JsonProperty("hit_count")
    private Long hitCount;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FieldValueItem {
        private String value;
        private Long hits;
    }
}
