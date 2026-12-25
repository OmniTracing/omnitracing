package io.omnitracing.common.util.match;

import lombok.Getter;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 单个匹配条件：字段名 + 算子 + 期望值列表。
 *
 * <p>PROVISIONAL：原内部基础库 {@code legacy internal common-util} 的本地替身
 * （该制品不在外网 Maven 仓库）。</p>
 *
 * <p>契约按真实调用点反推（不是猜测）：</p>
 * <ul>
 *   <li>{@code RuleFieldCatalog#matches}：{@code new MatchCondition(String, MatchConditionOperEnum, List<String>)}</li>
 *   <li>领域模型 {@code dto.decision.MatchCondition} 的注释写明原类"无无参构造"，
 *       因此这里刻意不提供无参构造与 builder，保持与原类型同形。</li>
 * </ul>
 */
@Getter
public class MatchCondition implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 字段名，如 severity / serviceName / title / labels.xxx */
    private final String key;

    /** 算子 */
    private final MatchConditionOperEnum oper;

    /** 期望值列表（全部字符串）；标量算子单元素，IN/NOT_IN 多元素 */
    private final List<String> vals;

    public MatchCondition(String key, MatchConditionOperEnum oper, List<String> vals) {
        this.key = key;
        this.oper = oper;
        this.vals = vals == null ? Collections.<String>emptyList() : vals;
    }
}
