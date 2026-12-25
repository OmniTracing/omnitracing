package io.omnitracing.observation.observequeryservice.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MetricLabel {
    private Long id;

    @JsonProperty("metric_group_id")
    private Long metricGroupId;

    @JsonProperty("label_key")
    private String labelKey;

    private String source;

    @JsonProperty("label_alias")
    private String labelAlias;

    @JsonProperty("Deleted")
    private Integer deleted;

    @JsonProperty("CreateAt")
    private String createAt;

    @JsonProperty("create_by")
    private String createBy;

    @JsonProperty("update_at")
    private String updateAt;

    @JsonProperty("update_by")
    private String updateBy;
}
