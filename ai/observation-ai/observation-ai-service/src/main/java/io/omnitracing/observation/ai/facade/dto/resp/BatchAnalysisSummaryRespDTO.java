package io.omnitracing.observation.ai.facade.dto.resp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Map;

/**
 * @date 2026/7/10
 * @description
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class BatchAnalysisSummaryRespDTO implements Serializable {
    private Map<String, Boolean> result;
}
