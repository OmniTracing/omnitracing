package io.omnitracing.observation.core.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.Getter;

import java.io.Serializable;
import java.util.Date;

/**
 * @create 2025/10/21 14:56
 * @description TODO
 */
@Data
@TableName("ob_targets")
public class ObTarget implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    @JsonProperty("project_id")
    private String projectId;

    @JsonProperty("biz_group_id")
    private String bizGroupId;

    @JsonProperty("target_id")
    private String targetId;

    @JsonProperty("target_type")
    private String targetType;

    @JsonProperty("language")
    private String language;

    @JsonProperty("alias")
    private String alias;

    @JsonProperty("protocol")
    private String protocol;

    @JsonProperty("ingest_method")
    private String ingestMethod;

    @JsonProperty("ingest_status")
    private String ingestStatus;

    @JsonProperty("probe_type")
    private String probeType;

    private String createBy;

    private String updateBy;

    private Date createAt;

    private Date updateAt;

    private String deleted;
}
