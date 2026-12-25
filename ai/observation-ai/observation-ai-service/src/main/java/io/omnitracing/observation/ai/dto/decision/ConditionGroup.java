package io.omnitracing.observation.ai.dto.decision;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 一组匹配条件 + 逻辑关系。
 *
 * <p>本期仅支持单层 {@code logicOp}(AND/OR),条件行之间无嵌套分组。</p>
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConditionGroup implements Serializable {

    private static final long serialVersionUID = 1L;

    @Builder.Default
    private LogicOp logicOp = LogicOp.AND;

    @Builder.Default
    private List<MatchCondition> conditions = Collections.emptyList();
}
