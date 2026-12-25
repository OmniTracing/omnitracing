package io.omnitracing.observation.ai.facade.dto.req;

import lombok.Data;

import java.io.Serializable;

/**
 * @date 2026/7/10
 * @description 分析总结请求DTO
 */
@Data
public class AnalysisSummaryReqDTO implements Serializable {
    /**
     * 故障ID
     */
    private String incidentId;
}
