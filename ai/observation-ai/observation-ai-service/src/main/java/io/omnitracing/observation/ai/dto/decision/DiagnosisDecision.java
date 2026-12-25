package io.omnitracing.observation.ai.dto.decision;

import io.omnitracing.observation.ai.enums.DiagnosisDecisionEnum;
import io.omnitracing.observation.ai.enums.SkipReasonCode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 决策结果(模块 D 输出,模块 C 主链路消费)。
 *
 * <p>M2.2 起恢复落库到 {@code obs_ai_diagnosis_decision_record}:
 * 本对象既在内存流转 + 日志,也作为决策审计快照持久化。</p>
 *
 * <p>语义对照:</p>
 * <ul>
 *   <li>TRIGGER:hitRuleId 可空(兜底触发);linkedSessionId 空;skipReasonCode 空</li>
 *   <li>REUSE:linkedSessionId 必填;skipReasonCode=DUPLICATE</li>
 *   <li>IGNORE:skipReasonCode 必填(SWITCH_OFF/RULE_HIT_SKIP/NO_RULE_MATCH/PARSE_FAILED)</li>
 *   <li>LIMITED:skipReasonCode=RATE_LIMITED</li>
 *   <li>DEGRADED:skipReasonCode=CIRCUIT_BREAKER_OPEN</li>
 * </ul>
 *
 * @since M1.4 (Story 135358488 模块 D)
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DiagnosisDecision {

    /** 决策结果枚举。 */
    private DiagnosisDecisionEnum decision;

    /** 命中的规则 ID(TRIGGER 命中规则时填;兜底/REUSE/IGNORE 可空)。 */
    private Long hitRuleId;

    /** 跳过/限流/降级原因码(TRIGGER 为 null)。 */
    private SkipReasonCode skipReasonCode;

    /** 跳过原因描述(可空,仅日志展示)。 */
    private String skipReasonDesc;

    /** REUSE 时被复用的现有 active session.id(字符串形式,匹配 DDL)。 */
    private String linkedSessionId;

    public boolean shouldTrigger() {
        return decision == DiagnosisDecisionEnum.TRIGGER;
    }

    public boolean isReuse() {
        return decision == DiagnosisDecisionEnum.REUSE;
    }
}
