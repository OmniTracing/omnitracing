package io.omnitracing.observation.ai.handler.abst;

import io.omnitracing.observation.ai.config.OpenTelemetryConstants;
import io.omnitracing.observation.ai.handler.context.AnalysisContext;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributesBuilder;
import io.opentelemetry.api.metrics.LongCounter;
import lombok.extern.slf4j.Slf4j;

/**
 * @date 2026/6/23
 * @description 抽象故障分析处理器，使用模板方法模式 + 责任链模式。
 */
@Slf4j
public abstract class AbstractAnalysisHandler {

    /** 下一个处理器 */
    private AbstractAnalysisHandler nextHandler;

    /** Agent 统一事件计数器 */
    private LongCounter agentEventCounter;

    public void setAgentEventCounter(LongCounter agentEventCounter) {
        this.agentEventCounter = agentEventCounter;
    }

    public AbstractAnalysisHandler setNext(AbstractAnalysisHandler nextHandler) {
        this.nextHandler = nextHandler;
        return nextHandler;
    }

    /**
     * 处理请求（模板方法）。
     */
    public final void handle(AnalysisContext context) {
        if (!shouldHandle(context)) {
            return;
        }
        if (context.isBreak()) {
            log.info("责任链在 {} 之前中断（上一步骤:{}）", getName(), context.getStepName());
            return;
        }

        log.info("责任链执行至步骤:{},开始处理...", getName());
        try {
            boolean shouldContinue = doHandle(context);
            context.setBreak(!shouldContinue);
        } catch (Exception e) {
            log.error("handle has failed:", e);
            throw e;
        }

        if (nextHandler != null) {
            nextHandler.handle(context);
        }
    }

    public String getName() {
        return this.getClass().getSimpleName();
    }

    protected boolean shouldHandle(AnalysisContext context) {
        return true;
    }

    protected abstract boolean doHandle(AnalysisContext context);

    /** 记录本 Handler 主动拦截的次数，埋点失败不影响主流程。子类在 return false 前调用。 */
    protected void recordSkip(AnalysisContext context) {
        if (agentEventCounter == null) {
            return;
        }
        try {
            AttributesBuilder attrs = Attributes.builder()
                    .put(AttributeKey.stringKey(OpenTelemetryConstants.EVENT), OpenTelemetryConstants.EVENT_HANDLER_BLOCK)
                    .put(AttributeKey.stringKey(OpenTelemetryConstants.SOURCE), resolveSource(context))
                    .put(AttributeKey.stringKey(OpenTelemetryConstants.HANDLER), getName());
            String lastStep = context.getStepName();
            if (lastStep != null) {
                attrs.put(AttributeKey.stringKey("last_step"), lastStep);
            }
            agentEventCounter.add(1, attrs.build());
        } catch (Exception e) {
            log.warn("record handler block metric failed", e);
        }
    }

    /** 从上下文中解析来源标签。 */
    private String resolveSource(AnalysisContext context) {
        if (context.getSourceMeta() != null && context.getSourceMeta().getEntry() != null) {
            return context.getSourceMeta().getEntry().toLowerCase();
        }
        return "unknown";
    }
}