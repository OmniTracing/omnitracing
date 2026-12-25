package io.omnitracing.observation.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @date 2026/7/15
 * @description
 */
@Data
@TableName("obs_ai_alert_record")
public class AiAlertRecord {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 原始告警id
     */
    private String alertEventId;

    /**
     * 故障id
     */
    private String incidentId;

    /**
     * 来源
     */
    private String source;

    /**
     * 严重等级
     */
    private String severity;

    /**
     * 服务名称
     */
    private String serviceName;

    /**
     * 标题
     */
    private String title;

    /**
     * 摘要
     */
    private String summary;

    /**
     * 原始信息
     */
    private String rawMessage;

    /**
     * 解析错误信息
     */
    private String parseErrorMsg;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;

}