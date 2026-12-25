package io.omnitracing.observation.ai.service.diagnosis.client.handler.abst;

import io.omnitracing.observation.ai.config.OpenTelemetryConstants;
import io.omnitracing.observation.ai.dto.chat.KnotSseEventObj;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributesBuilder;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.metrics.LongCounter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

/**
 * @date 2026/8/4
 * @description 带 OpenTelemetry 埋点的中间层
 */
@Slf4j
public abstract class MetricsAgentStreamHandler extends AbstractAgentStreamHandler {

    // ===================== OpenTelemetry 指标（由工厂 setter 注入） =====================

    /** 对话次数计数器 */
    @Setter
    private LongCounter agentChatCounter;

    /** 对话耗时直方图（单位：秒） */
    @Setter
    private DoubleHistogram agentChatDuration;

    /** 对话结果计数器（done / failed） */
    @Setter
    private LongCounter agentChatResultCounter;

    /** 指标来源标签（如 kafka / page_chat / webhook） */
    @Setter
    private String metricSource;

    // ===================== 运行时状态 =====================

    /** 流开始时间戳（毫秒） */
    private Long startTime;

    // ===================== 重写模板方法，增加埋点逻辑 =====================

    @Override
    protected void doOnStart(KnotSseEventObj knotSseEventObj) {
        this.startTime = System.currentTimeMillis();

        // 对话次数 +1
        safeRecord(() -> {
            if (agentChatCounter != null) {
                agentChatCounter.add(1, metricAttrs());
            }
        });

    }

    @Override
    protected void doOnEventCallBack(KnotSseEventObj knotSseEventObj) {
        onEventCallBackWithMetrics(knotSseEventObj);
    }

    @Override
    protected void doOnComplete(KnotSseEventObj knotSseEventObj) {
        // 记录耗时（毫秒 → 秒）
        safeRecord(() -> {
            double costSeconds = calcCostMs() / 1000.0;
            if (agentChatDuration != null) {
                agentChatDuration.record(costSeconds, metricAttrs());
            }
            if (agentChatResultCounter != null) {
                agentChatResultCounter.add(1, resultAttrs("done"));
            }
        });

        log.info("agent stream complete, conversationId={}, cost={}ms", getConversationId(), calcCostMs());
        onCompleteWithMetrics(knotSseEventObj);
    }

    @Override
    protected void doOnError(Throwable error) {
        // 记录耗时 + 失败计数
        safeRecord(() -> {
            double costSeconds = calcCostMs() / 1000.0;
            if (agentChatDuration != null) {
                agentChatDuration.record(costSeconds, metricAttrs());
            }
            if (agentChatResultCounter != null) {
                agentChatResultCounter.add(1, resultAttrs("failed"));
            }
        });

        log.error("agent stream error, conversationId={}, cost={}ms", getConversationId(), calcCostMs(), error);
        onErrorWithMetrics(error);
    }

    // ===================== 业务钩子 - 子类按需重写 =====================

    protected void onEventCallBackWithMetrics(KnotSseEventObj knotSseEventObj) {
    }

    protected void onCompleteWithMetrics(KnotSseEventObj knotSseEventObj) {
    }

    protected void onErrorWithMetrics(Throwable error) {
    }

    // ===================== 内部工具 =====================

    private long calcCostMs() {
        return startTime != null ? System.currentTimeMillis() - startTime : -1L;
    }

    private String getConversationId() {
        return ctx != null ? ctx.getConversationId() : "unknown";
    }

    /** 构建基础标签：source + agent_id */
    private Attributes metricAttrs() {
        AttributesBuilder attrs = Attributes.builder();
        attrs.put(AttributeKey.stringKey(OpenTelemetryConstants.SOURCE), metricSource != null ? metricSource : "kafka");
        attrs.put(AttributeKey.stringKey(OpenTelemetryConstants.AGENT_ID), "knot");
        return attrs.build();
    }

    /** 构建结果标签：在基础标签之上追加 status */
    private Attributes resultAttrs(String status) {
        AttributesBuilder attrs = Attributes.builder();
        attrs.put(AttributeKey.stringKey(OpenTelemetryConstants.SOURCE), metricSource != null ? metricSource : "kafka");
        attrs.put(AttributeKey.stringKey(OpenTelemetryConstants.AGENT_ID), "knot");
        attrs.put(AttributeKey.stringKey(OpenTelemetryConstants.STATUS), status);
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