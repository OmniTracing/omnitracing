package io.omnitracing.observation.ai.vo.req;

import lombok.Data;

/**
 * 结构化结论手动重贴请求 VO。
 *
 * @since M2.2
 */
@Data
public class WorkflowRetriggerReqVO {

    /**
     * 故障 ID
     */
    private String incidentId;
}
