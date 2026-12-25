package io.omnitracing.observation.ai.enums;

/**
 * 决策枚举:{@code DiagnosisDecisionService.decide()} 6 步决策的输出。
 *
 * <ul>
 *   <li>{@link #TRIGGER} — 通过决策,需新建公共首轮会话并投递 agent_task</li>
 *   <li>{@link #IGNORE}  — 不触发诊断(总开关关闭 / 规则跳过 / 无规则匹配)</li>
 *   <li>{@link #REUSE}   — 复用已存在的 active 公共会话(linkedSessionId 必填)</li>
 *   <li>{@link #LIMITED} — QPM/并发限流命中,本次不触发</li>
 *   <li>{@link #DEGRADED}— 熔断器开启(M2 模块 L 启用),走降级响应</li>
 * </ul>
 *
 * <p>M2.2 起决策结果恢复落库到 {@code obs_ai_diagnosis_decision_record},
 * 本枚举既在内存流转 + 日志中使用,也作为决策审计快照持久化。</p>
 *
 * @since M1.4 (Story 135358488 模块 D)
 */
public enum DiagnosisDecisionEnum {

    TRIGGER,
    IGNORE,
    REUSE,
    LIMITED,
    DEGRADED;
}
