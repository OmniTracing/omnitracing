package io.omnitracing.observation.core.model.metric;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.observation.core.common.enums.SourceType;
import io.omnitracing.observation.core.model.BaseModel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.logging.log4j.util.Strings;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * @create 2025/10/13 16:54
 * @description TODO
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName("metric_group")
public class MetricGroup extends BaseModel  {

    @JsonProperty("metric_group_key")
    private String metricGroupKey;

    @JsonProperty("metric_group_alias")
    private String metricGroupAlias;

    @JsonProperty("source")
    @TableField("metric_group_source")
    private SourceType source;

    @JsonProperty("target_id")
    private String targetId;

    @JsonProperty("target_ids")
    @TableField(exist = false)
    private List<String> targetIds = new ArrayList<>();

    @JsonProperty("target_type")
    @TableField(exist = false)
    private String targetType;

    @JsonProperty("metrics")
    @TableField(exist = false)
    private List<MetricRegistry> metricRegistries;

    @JsonProperty("labels")
    @TableField(exist = false)
    private List<MetricLabel> metricLabels;

    /**
     * 缓存版本快照：加载缓存时 metric_registry 表下最大 update_at
     * 用于读时轻量校验缓存是否过期（外部系统更新指标后，本地无法感知，通过此字段比对发现变更）
     */
    @TableField(exist = false)
    private Date cacheRegistryVersionAt;

    /**
     * 缓存版本快照：加载缓存时 metric_registry 表下指标数量
     * 用于识别新增/删除指标场景（这类变更不体现在 update_at 上）
     */
    @TableField(exist = false)
    private Long cacheRegistryCount;

    public MetricRegistry getMetricById(long id){
        if (metricRegistries == null || metricRegistries.isEmpty()){
            return null;
        }
        return this.metricRegistries.stream().filter(metric -> metric.getId().equals(id)).findFirst().orElse(null);
    }

    public MetricRegistry getMetricByName(String metricName){
        if (Strings.isEmpty(metricName)) {
            return null;
        }
        if (metricRegistries == null || metricRegistries.isEmpty()){
            return null;
        }
        return this.metricRegistries.stream().filter(metric -> metric.getMetricAlias().equals(metricName)).findFirst().orElse(null);
    }
}
