package io.omnitracing.observation.ai.enums;

/**
 * 诊断生命周期统一状态枚举(M2.1 合并自 {@code AgentTaskStatus} + {@code SessionStatus})。
 *
 * <p>合并 {@code obs_ai_diagnosis_agent_task} 到 {@code obs_ai_incident_analysis_record} 后,
 * 该枚举为状态机唯一来源,落库 {@code ai_analysis_status} 字段。</p>
 *
 * <p><b>分组:</b></p>
 * <ul>
 *   <li><b>业务可见(落库值,8 个)</b>:PENDING/RUNNING/DONE/FAILED/CANCELLED/LIMITED/SKIPPED/DEGRADED</li>
 *   <li><b>调度内部(不落库,2 个)</b>:SUCCEEDED(chat 成功,落库前转 DONE)、
 *       REJECTED(线程池满,落库前转 FAILED+error_code='POOL_REJECTED')</li>
 * </ul>
 *
 * <p><b>对外可见落库值集合 = 8 个</b>,与原 {@code SessionStatus} 落库值 1:1 对应,不破坏 SSE/API 契约。
 * SUCCEEDED/REJECTED 在 {@code AgentRuntimeServiceImpl} 状态机出口被收敛为 DONE/FAILED,
 * 不依赖 MySQL 触发器或额外 CASE 表达式。</p>
 *
 * <p><b>状态值语义:</b></p>
 * <table>
 * <caption>DiagnosisLifecycleStatus 值定义</caption>
 * <tr><th>值</th><th>业务可见</th><th>调度内部</th><th>含义</th></tr>
 * <tr><td>PENDING</td><td>✓</td><td>✓</td><td>调度入队 / 业务待执行</td></tr>
 * <tr><td>RUNNING</td><td>✓</td><td>✓</td><td>调度执行中 / 业务运行中</td></tr>
 * <tr><td>SUCCEEDED</td><td>—</td><td>✓</td><td>调度语义:chat 成功完成(落库前转 DONE)</td></tr>
 * <tr><td>DONE</td><td>✓</td><td>—</td><td>业务终态:诊断完成</td></tr>
 * <tr><td>FAILED</td><td>✓</td><td>✓</td><td>业务/调度终态:失败</td></tr>
 * <tr><td>CANCELLED</td><td>✓</td><td>✓</td><td>业务/调度终态:用户主动取消</td></tr>
 * <tr><td>LIMITED</td><td>✓</td><td>✓</td><td>业务/调度终态:限流命中</td></tr>
 * <tr><td>REJECTED</td><td>—</td><td>✓</td><td>调度语义:线程池满拒绝(落库前转 FAILED+error_code='POOL_REJECTED')</td></tr>
 * <tr><td>SKIPPED</td><td>✓</td><td>—</td><td>业务终态:决策层直接判定不触发</td></tr>
 * <tr><td>DEGRADED</td><td>✓</td><td>—</td><td>业务终态:熔断命中(Module L 预留)</td></tr>
 * </table>
 *
 * @since M2.1 (Story 135358488 agent_task 合并)
 */
public enum DiagnosisLifecycleStatus {

    PENDING,
    RUNNING,
    SUCCEEDED,
    DONE,
    FAILED,
    CANCELLED,
    LIMITED,
    REJECTED,
    SKIPPED,
    DEGRADED;

    /**
     * 是否终态(不可再迁出)。仅 PENDING/RUNNING 可迁出;SUCCEEDED/REJECTED 虽为调度内部值,
     * 但不会作为 {@code from} 出现(落库前即被转换),同样视为不可迁出。
     */
    public boolean isTerminal() {
        return this != PENDING && this != RUNNING;
    }

    /**
     * 是否调度内部值(不落库)。SUCCEEDED/REJECTED 在状态机出口被转换为业务值。
     */
    public boolean isSchedulerInternal() {
        return this == SUCCEEDED || this == REJECTED;
    }

    /**
     * 是否可复用(同 incident 再次告警时复用现有会话,而非重新诊断)。
     *
     * <p>可复用:已完成(DONE)、进行中(RUNNING)、待执行(PENDING)。
     * 不可复用(需重新触发新一次诊断):FAILED/CANCELLED/LIMITED/SKIPPED/DEGRADED。</p>
     *
     * <p>语义:这些状态表示"本次诊断尝试已死",同 incident 再来一条告警时应建新 attempt,
     * 而非复用旧的失败/取消会话(否则 runtime 因终态 CAS 不命中而永不执行)。</p>
     */
    public boolean isReusable() {
        return this == PENDING || this == RUNNING || this == DONE;
    }

    /**
     * 按 status 字符串判断是否可复用(防御性:null/未知值返回 false,触发重新诊断自愈)。
     *
     * @param statusName 落库的 ai_analysis_status 字符串值
     * @return true 表示该会话状态可被复用;false 表示需重新触发新诊断
     */
    public static boolean isReusableStatus(String statusName) {
        if (statusName == null) {
            return false;
        }
        try {
            return DiagnosisLifecycleStatus.valueOf(statusName).isReusable();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
