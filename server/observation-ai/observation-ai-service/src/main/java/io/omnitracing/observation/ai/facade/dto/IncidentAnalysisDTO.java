package io.omnitracing.observation.ai.facade.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @date 2026/6/23
 * @description 故障分析DTO（Kafka消息体）
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class IncidentAnalysisDTO implements Serializable {

    /**
     * 故障id
     */
    private String incidentId;

    /**
     * 故障描述
     */
    private String description;

    /**
     * 故障标题
     */
    private String title;

    /**
     * 故障标签
     */
    private Map<String, String> labels;

    /**
     * 业务组id
     */
    private Long groupId;

    /**
     * 业务组名称
     */
    private String groupName;

    /**
     * 事件时间
     */
    private Long eventTime;

    /**
     * 严重程度
     */
    private String severity;

}
