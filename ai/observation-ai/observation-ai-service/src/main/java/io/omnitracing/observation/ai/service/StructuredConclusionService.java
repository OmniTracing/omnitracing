package io.omnitracing.observation.ai.service;

/**
 * 结构化结论服务。
 *
 * <p>自动路径异步最佳努力生成；手工路径同步调用 Dify 并返回持久化结果。</p>
 *
 * @since M2.2
 */
public interface StructuredConclusionService {

    /**
     * 异步触发结构化结论生成。
     *
     * <p>workflowEnabled=false 时跳过；提交或生成失败只记录日志，不影响主链路。</p>
     *
     * @param aiConversationId AI 对话 ID
     */
    void triggerAsync(String aiConversationId);

    /**
     * 同步手工生成结构化结论。
     *
     * <p>前置条件：最新记录 DONE、analysisSummary 非空、workflowResult 为空，不满足抛 BusinessException；
     * Dify 调用失败向调用方抛出异常。</p>
     *
     * @param incidentId 故障 ID
     * @param operator   操作用户名
     * @return 持久化的 workflowResult JSON
     */
    String generateManually(String incidentId, String operator);
}