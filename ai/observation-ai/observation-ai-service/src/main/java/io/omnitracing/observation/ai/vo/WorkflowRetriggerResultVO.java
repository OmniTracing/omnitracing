package io.omnitracing.observation.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 结构化结论手动重贴响应 VO。
 *
 * @since M2.2
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowRetriggerResultVO {

    /**
     * 持久化的 workflowResult JSON。
     */
    private String workflowResult;
}
