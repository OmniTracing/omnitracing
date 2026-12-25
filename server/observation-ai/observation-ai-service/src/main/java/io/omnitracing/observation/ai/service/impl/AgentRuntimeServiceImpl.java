package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.config.OpenTelemetryConstants;
import io.omnitracing.observation.ai.enums.ChatSourceEnum;
import io.omnitracing.observation.ai.handler.context.AnalysisContext;
import io.omnitracing.observation.ai.service.AgentRuntimeService;
import io.omnitracing.observation.ai.service.diagnosis.client.ConversationContext;
import io.omnitracing.observation.ai.service.diagnosis.client.DiagnosisAgentClient;
import io.omnitracing.observation.ai.service.diagnosis.client.factory.AgentStreamHandlerFactory;
import io.omnitracing.observation.ai.service.diagnosis.client.AgentStreamHandler;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.LongCounter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;

/**
 * Agent 运行时实现(M2.1 合并后:单表 incident_analysis_record 出队 + 单 CAS 终态)。
 *
 * @since M1.6 (Story 135358488 模块 F);M2.1 合并改造切单表
 */
@Slf4j
@Service
public class AgentRuntimeServiceImpl implements AgentRuntimeService {

    @Resource
    private PromptBuilder promptBuilder;

    @Resource
    private DiagnosisAgentClient agentClient;

    @Resource
    private DiagnosisAppConfig config;

    @Resource
    private ThreadPoolTaskExecutor aiTaskExecutor;

    @Autowired
    private AgentStreamHandlerFactory agentStreamHandlerFactory;

    @Resource(name = "agentEventCounter")
    private LongCounter agentEventCounter;

    @Override
    public void submitAsync(AnalysisContext analysisContext) {
        String message = promptBuilder.buildPublicInitialPrompt(analysisContext.getIncidentAnalysisDTO());
        aiTaskExecutor.submit(() -> {
            try {
                this.doChatToAgent(analysisContext, message);
            } catch (Exception e) {
                log.error("[runtime] executeTask unexpected error, aiConversationId={}", analysisContext.getAiConversationId(), e);
            }
        });
    }

    /**
     * 向 Agent 发送消息
     *
     * @param analysisContext 分析上下文
     * @param message         提示词消息
     */
    private void doChatToAgent(AnalysisContext analysisContext, String message) {
        ConversationContext ctx = ConversationContext.builder()
                .conversationId(analysisContext.getAiConversationId())
                .agentId(this.config.getSystemChatAgentId())
                .model(this.config.getAgentDefaultModel())
                .chatUser(this.config.getAgentTeamUser())
                .newSession(true)
                .build();

        String sourceCode = resolveChatSource(analysisContext);

        // 触发计数：通过过滤/限流后真正准备调用 Agent 时记录，与 requestInCounter 时间错位极小
        recordTrigger(sourceCode);

        AgentStreamHandler agentStreamHandler =
                agentStreamHandlerFactory.createKafkaConsumeAgentStreamHandler(ctx, sourceCode);
        agentClient.chat(ctx, message, agentStreamHandler);
    }

    /**
     * 记录 Agent 触发次数，埋点失败不影响主流程。
     */
    private void recordTrigger(String source) {
        try {
            Attributes attributes = Attributes.builder()
                    .put(AttributeKey.stringKey(OpenTelemetryConstants.EVENT), OpenTelemetryConstants.EVENT_TRIGGER)
                    .put(AttributeKey.stringKey(OpenTelemetryConstants.SOURCE), source)
                    .build();
            agentEventCounter.add(1, attributes);
        } catch (Exception ex) {
            log.warn("record agent trigger metric failed, source={}", source, ex);
        }
    }

    /**
     * 从分析上下文中解析对话来源编码。
     *
     * @param analysisContext 分析上下文
     * @return ChatSourceEnum 编码，兜底返回 KAFKA
     */
    private String resolveChatSource(AnalysisContext analysisContext) {
        if (analysisContext.getSourceMeta() == null
                || analysisContext.getSourceMeta().getEntry() == null) {
            return ChatSourceEnum.KAFKA.getCode();
        }
        return analysisContext.getSourceMeta().getEntry().toLowerCase();
    }
}