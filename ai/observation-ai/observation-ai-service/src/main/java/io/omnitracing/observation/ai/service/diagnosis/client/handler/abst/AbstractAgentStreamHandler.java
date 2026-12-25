package io.omnitracing.observation.ai.service.diagnosis.client.handler.abst;

import io.omnitracing.observation.ai.dto.chat.KnotSseEventObj;
import io.omnitracing.observation.ai.service.diagnosis.client.AgentStreamHandler;
import io.omnitracing.observation.ai.service.diagnosis.client.ConversationContext;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

import static io.omnitracing.observation.ai.enums.StreamEventType.TEXT_MESSAGE_CONTENT;

/**
 * @date 2026/8/4
 * @description 抽象 AgentStreamHandler，遵循模板方法模式。
 */
@Slf4j
public abstract class AbstractAgentStreamHandler implements AgentStreamHandler {

    /** 收集所有 SSE 事件对象，供子类提取文本/追溯（final 防止外部整体替换） */
    protected final List<KnotSseEventObj> sseEventObjs = new ArrayList<>();

    /** 对话上下文（每次对话独立设置） */
    @Setter
    @Getter
    protected ConversationContext ctx;

    // ===================== AgentStreamHandler 实现（模板方法骨架，final 防止子类绕过） =====================

    @Override
    public final void onStart(KnotSseEventObj knotSseEventObj) {
        sseEventObjs.add(knotSseEventObj);
        doOnStart(knotSseEventObj);
    }

    @Override
    public final void onEventCallBack(KnotSseEventObj knotSseEventObj) {
        sseEventObjs.add(knotSseEventObj);
        doOnEventCallBack(knotSseEventObj);
    }

    @Override
    public final void onComplete(KnotSseEventObj knotSseEventObj) {
        sseEventObjs.add(knotSseEventObj);
        doOnComplete(knotSseEventObj);
    }

    @Override
    public final void onError(Throwable error) {
        doOnError(error);
    }

    // ===================== 模板方法 - 子类扩展点 =====================

    protected void doOnStart(KnotSseEventObj knotSseEventObj) {
    }

    protected void doOnEventCallBack(KnotSseEventObj knotSseEventObj) {
    }

    protected void doOnComplete(KnotSseEventObj knotSseEventObj) {
    }

    protected void doOnError(Throwable error) {
    }

    // ===================== 公共工具方法 =====================

    /**
     * 从收集的 SSE 事件中提取纯文本内容
     */
    protected String extractTextContent() {
        StringBuilder sb = new StringBuilder();
        for (KnotSseEventObj obj : sseEventObjs) {
            String text = TEXT_MESSAGE_CONTENT.name().equals(obj.getType()) ? obj.getDelta() : null;
            if (text != null) {
                sb.append(text);
            }
        }
        return sb.toString();
    }
}
