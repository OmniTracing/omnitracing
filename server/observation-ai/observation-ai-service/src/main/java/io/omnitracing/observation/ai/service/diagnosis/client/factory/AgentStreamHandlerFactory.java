package io.omnitracing.observation.ai.service.diagnosis.client.factory;

import io.omnitracing.observation.ai.enums.ChatSourceEnum;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.AiMessageRecordService;
import io.omnitracing.observation.ai.service.SseService;
import io.omnitracing.observation.ai.service.StructuredConclusionService;
import io.omnitracing.observation.ai.service.diagnosis.client.AgentStreamHandler;
import io.omnitracing.observation.ai.service.diagnosis.client.ConversationContext;
import io.omnitracing.observation.ai.service.diagnosis.client.RedisStreamPublisher;
import io.omnitracing.observation.ai.service.diagnosis.client.handler.KafkaConsumeAgentStreamHandler;
import io.omnitracing.observation.ai.service.diagnosis.client.handler.UserChatAgentStreamHandler;
import io.omnitracing.observation.ai.service.diagnosis.client.handler.decorator.MetricsAgentStreamHandlerDecorator;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.metrics.LongCounter;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * @date 2026/8/4
 * @description Agent 流处理器工厂。以「组合 + 装饰器」方式为业务 handler 追加横切关注点（埋点等）。
 */
@Component
public class AgentStreamHandlerFactory {

    /** Agent 标识（当前只有 knot，后续可从配置注入） */
    private static final String AGENT_ID = "knot";

    // ===================== 业务 Service =====================

    @Resource
    private AiIncidentAnalysisRecordService aiIncidentAnalysisRecordService;

    @Resource
    private RedisStreamPublisher redisStreamPublisher;

    @Resource
    private StructuredConclusionService structuredConclusionService;

    @Resource
    private AiMessageRecordService messageRecordService;

    @Resource
    private SseService sseService;

    // ===================== OpenTelemetry 指标 =====================

    @Resource(name = "agentEventCounter")
    private LongCounter agentEventCounter;

    @Resource(name = "agentChatDuration")
    private DoubleHistogram agentChatDuration;

    /**
     * 创建 kafka 消费 agent 流处理器
     *
     * @param ctx        对话上下文
     * @param sourceCode 对话来源编码（{@link ChatSourceEnum#getCode()}）
     */
    public AgentStreamHandler createKafkaConsumeAgentStreamHandler(ConversationContext ctx, String sourceCode) {
        KafkaConsumeAgentStreamHandler biz = new KafkaConsumeAgentStreamHandler();
        // 业务 Service
        biz.setAiIncidentAnalysisRecordService(aiIncidentAnalysisRecordService);
        biz.setRedisStreamPublisher(redisStreamPublisher);
        biz.setStructuredConclusionService(structuredConclusionService);
        // 上下文
        biz.setCtx(ctx);
        // 包装埋点装饰器
        return wrapWithMetrics(biz, sourceCode);
    }

    /**
     * 创建用户聊天 agent 流处理器
     */
    public AgentStreamHandler createUserChatAgentStreamHandler(ConversationContext ctx, Long userChatSessionId) {
        UserChatAgentStreamHandler biz = new UserChatAgentStreamHandler();
        // 业务 Service
        biz.setUserChatSessionId(userChatSessionId);
        biz.setMessageRecordService(messageRecordService);
        biz.setSseService(sseService);
        // 上下文
        biz.setCtx(ctx);
        // 包装埋点装饰器
        return wrapWithMetrics(biz, ChatSourceEnum.PAGE_CHAT.getCode());
    }

    /**
     * 用埋点装饰器包装业务 handler。未来若追加链路追踪 / 审计等横切关注点，
     * 只需继续 new XxxDecorator(previous, ...) 即可，无需改动业务 handler。
     */
    private AgentStreamHandler wrapWithMetrics(AgentStreamHandler biz, String source) {
        return new MetricsAgentStreamHandlerDecorator(
                biz,
                agentEventCounter,
                agentChatDuration,
                source,
                AGENT_ID
        );
    }
}