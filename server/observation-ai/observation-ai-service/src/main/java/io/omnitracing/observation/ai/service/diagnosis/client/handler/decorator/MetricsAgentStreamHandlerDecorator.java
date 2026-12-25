package io.omnitracing.observation.ai.service.diagnosis.client.handler.decorator;

import io.omnitracing.observation.ai.config.OpenTelemetryConstants;
import io.omnitracing.observation.ai.dto.chat.KnotSseEventObj;
import io.omnitracing.observation.ai.service.diagnosis.client.AgentStreamHandler;
import io.omnitracing.observation.ai.service.diagnosis.client.ConversationContext;
import io.omnitracing.observation.ai.service.diagnosis.client.handler.abst.AbstractAgentStreamHandler;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributesBuilder;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.metrics.LongCounter;
import lombok.extern.slf4j.Slf4j;

/**
 * OpenTelemetry 埋点装饰器：以组合方式为任意 {@link AgentStreamHandler} 增加统一事件计数、耗时等指标，
 * 业务 handler 无需感知。
 *
 * <p>调用链：Caller → MetricsAgentStreamHandlerDecorator → 业务 Handler</p>
 *
 * @date 2026/8/12
 */
@Slf4j
public class MetricsAgentStreamHandlerDecorator implements AgentStreamHandler {

    /** 被装饰的业务 handler */
    private final AgentStreamHandler delegate;

    /** Agent 统一事件计数器 */
    private final LongCounter agentEventCounter;

    /** 对话耗时直方图（单位：秒） */
    private final DoubleHistogram agentChatDuration;

    /** 指标来源标签（如 kafka / page_chat / webhook） */
    private final String metricSource;

    /** Agent 标识 */
    private final String agentId;

    /** 流开始时间戳（毫秒） */
    private Long startTime;

    public MetricsAgentStreamHandlerDecorator(AgentStreamHandler delegate,
                                              LongCounter agentEventCounter,
                                              DoubleHistogram agentChatDuration,
                                              String metricSource,
                                              String agentId) {
        this.delegate = delegate;
        this.agentEventCounter = agentEventCounter;
        this.agentChatDuration = agentChatDuration;
        this.metricSource = metricSource;
        this.agentId = agentId;
    }

    // ===================== AgentStreamHandler 委派 + 埋点 =====================

    @Override
    public void onStart(KnotSseEventObj knotSseEventObj) {
        this.startTime = System.currentTimeMillis();
        safeRecord(() -> {
            if (agentEventCounter != null) {
                agentEventCounter.add(1, eventAttrs(OpenTelemetryConstants.EVENT_CHAT_START));
            }
        });
        delegate.onStart(knotSseEventObj);
    }

    @Override
    public void onEventCallBack(KnotSseEventObj knotSseEventObj) {
        // 事件回调路径无埋点，直接透传
        delegate.onEventCallBack(knotSseEventObj);
    }

    @Override
    public void onComplete(KnotSseEventObj knotSseEventObj) {
        try {
            delegate.onComplete(knotSseEventObj);
        } finally {
            safeRecord(() -> {
                double costSeconds = calcCostMs() / 1000.0;
                if (agentChatDuration != null) {
                    agentChatDuration.record(costSeconds, baseAttrs());
                }
                if (agentEventCounter != null) {
                    agentEventCounter.add(1, eventAttrs(OpenTelemetryConstants.EVENT_CHAT_DONE));
                }
            });
            log.info("agent stream complete, conversationId={}, cost={}ms", getConversationId(), calcCostMs());
        }
    }

    @Override
    public void onError(Throwable error) {
        try {
            delegate.onError(error);
        } finally {
            safeRecord(() -> {
                double costSeconds = calcCostMs() / 1000.0;
                if (agentChatDuration != null) {
                    agentChatDuration.record(costSeconds, baseAttrs());
                }
                if (agentEventCounter != null) {
                    agentEventCounter.add(1, eventAttrs(OpenTelemetryConstants.EVENT_CHAT_FAILED));
                }
            });
            log.error("agent stream error, conversationId={}, cost={}ms", getConversationId(), calcCostMs(), error);
        }
    }

    // ===================== 内部工具 =====================

    private long calcCostMs() {
        return startTime != null ? System.currentTimeMillis() - startTime : -1L;
    }

    /** 从被装饰对象上尽力提取 conversationId 用于日志（不影响业务） */
    private String getConversationId() {
        if (delegate instanceof AbstractAgentStreamHandler) {
            ConversationContext ctx = ((AbstractAgentStreamHandler) delegate).getCtx();
            if (ctx != null) {
                return ctx.getConversationId();
            }
        }
        return "unknown";
    }

    /** 构建基础标签：source + agent_id */
    private Attributes baseAttrs() {
        AttributesBuilder attrs = Attributes.builder();
        attrs.put(AttributeKey.stringKey(OpenTelemetryConstants.SOURCE), metricSource != null ? metricSource : "kafka");
        attrs.put(AttributeKey.stringKey(OpenTelemetryConstants.AGENT_ID), agentId != null ? agentId : "knot");
        return attrs.build();
    }

    /** 构建事件标签：基础标签 + event */
    private Attributes eventAttrs(String event) {
        AttributesBuilder attrs = Attributes.builder();
        attrs.put(AttributeKey.stringKey(OpenTelemetryConstants.EVENT), event);
        attrs.put(AttributeKey.stringKey(OpenTelemetryConstants.SOURCE), metricSource != null ? metricSource : "kafka");
        attrs.put(AttributeKey.stringKey(OpenTelemetryConstants.AGENT_ID), agentId != null ? agentId : "knot");
        return attrs.build();
    }

    /** 安全记录指标，埋点异常不影响业务流程 */
    private void safeRecord(Runnable recordAction) {
        try {
            recordAction.run();
        } catch (Exception e) {
            log.warn("record otel metric failed, conversationId={}", getConversationId(), e);
        }
    }
}