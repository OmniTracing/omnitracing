package io.omnitracing.observation.ai.enums;

/**
 * 跳过/限制原因码(决策引擎输出,随 {@link DiagnosisDecision} 内存流转并写入决策审计表)。
 *
 * <p>M2.2 起决策结果恢复落库到 {@code obs_ai_diagnosis_decision_record},
 * 本枚举既用于日志/MDC,也用于决策结果持久化。</p>
 *
 * <p>当 {@link DiagnosisDecisionEnum} 为 {@code IGNORE/LIMITED/DEGRADED} 时填写,
 * {@code TRIGGER/REUSE} 不填(为 null)。</p>
 *
 * @since M1.4 (Story 135358488 模块 D)
 */
public enum SkipReasonCode {

    /** 总开关 diagnosis.enabled=false。 */
    SWITCH_OFF,

    /** 同 incidentId 已有 active 会话(REUSE 时也用此码,记录复用源)。 */
    DUPLICATE,

    /** 命中 QPM/并发限流。 */
    RATE_LIMITED,

    /** DB 规则匹配命中 action=skip。 */
    RULE_HIT_SKIP,

    /** 无任何规则匹配(兜底)。 */
    NO_RULE_MATCH,

    /** 熔断器 OPEN(M2 模块 L)。 */
    CIRCUIT_BREAKER_OPEN,

    /** 归一化失败(alertEvent 未通过校验)。 */
    PARSE_FAILED;
}
