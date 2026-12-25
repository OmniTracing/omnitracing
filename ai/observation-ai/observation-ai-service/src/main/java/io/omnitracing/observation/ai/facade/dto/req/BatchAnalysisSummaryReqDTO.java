package io.omnitracing.observation.ai.facade.dto.req;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * @date 2026/7/10
 * @description
 */
@Data
public class BatchAnalysisSummaryReqDTO implements Serializable {

    private List<String> incidentIds;
}
