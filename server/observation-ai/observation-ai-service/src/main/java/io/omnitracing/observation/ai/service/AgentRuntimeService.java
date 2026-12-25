package io.omnitracing.observation.ai.service;

import io.omnitracing.observation.ai.handler.context.AnalysisContext;

/**
 * Agent 运行时服务(模块 F 暴露的契约)。
 *
 * <p>职责:乐观锁出队 → 出队前限流 → 同步调 Knot → chunk 落库 → CAS 终态。</p>
 *
 * @since M1.6 (Story 135358488 模块 F)
 */
public interface AgentRuntimeService {

    /**
     * 异步提交一个诊断任务到 {@code diagnosis-agent-runner} 线程池执行。
     *
     * <p>队列满时捕获 {@link java.util.concurrent.RejectedExecutionException},
     * 在状态机出口把状态收敛为 {@code FAILED} + {@code error_code='POOL_REJECTED'}
     * (原 {@code REJECTED} 调度内部值不落库)。</p>
     *
     * @param analysisContext 和第三方平台的AI对话记录id(varchar(64),定位 incident_analysis_record)
     */
    void submitAsync(AnalysisContext analysisContext);


}
