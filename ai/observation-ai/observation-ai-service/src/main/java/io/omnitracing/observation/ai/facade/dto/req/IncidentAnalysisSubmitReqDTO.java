package io.omnitracing.observation.ai.facade.dto.req;

import lombok.Data;

import java.io.Serializable;

/**
 * @date 2026/7/9
 * @description 故障分析提交DTO
 */
@Data
public class IncidentAnalysisSubmitReqDTO implements Serializable {

    /**
     * 用户名
     */
    private String username;

    /**
     * 故障ID
     */
    private String incidentId;
}
