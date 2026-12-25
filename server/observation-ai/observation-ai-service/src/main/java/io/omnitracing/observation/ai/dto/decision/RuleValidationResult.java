package io.omnitracing.observation.ai.dto.decision;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 规则校验结果。
 *
 * @since M2.0 (Story diagnosis-trigger-rule-management Phase 5)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleValidationResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 是否有效(无 ERROR 级别问题) */
    private Boolean valid;

    /** 问题列表 */
    private List<RuleValidationIssue> issues;
}
