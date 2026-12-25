package io.omnitracing.observation.ai.facade.dto.resp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * @date 2026/7/9
 * @description 故障分析提交响应DTO
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class IncidentAnalysisSubmitRespDTO implements Serializable {

    private Long sessionId;
}
