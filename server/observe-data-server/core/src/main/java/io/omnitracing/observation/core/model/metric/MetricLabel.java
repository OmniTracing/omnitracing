package io.omnitracing.observation.core.model.metric;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.observation.core.common.enums.SourceType;
import io.omnitracing.observation.core.model.BaseModel;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;


/**
 * @create 2025/10/13 16:17
 * @description TODO
 */
@EqualsAndHashCode(callSuper = true)
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@TableName("metric_label")
public class MetricLabel  extends BaseModel {

    @JsonProperty("metric_group_id")
    private Long metricGroupId;

    @JsonProperty("label_key")
    private String labelKey;

    @JsonProperty("source")
    @TableField("metric_label_source")
    private SourceType source;

    @JsonProperty("label_alias")
    private String labelAlias;
}
