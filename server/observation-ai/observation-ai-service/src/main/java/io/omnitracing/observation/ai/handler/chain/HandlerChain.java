package io.omnitracing.observation.ai.handler.chain;

import io.omnitracing.observation.ai.handler.abst.AbstractAnalysisHandler;
import io.omnitracing.observation.ai.handler.context.AnalysisContext;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

/**
 * 责任链管理类,支持动态添加处理器和执行责任链
 *
 * @date 2026/6/23
 */
@Slf4j
public class HandlerChain {

    /**
     * 处理器列表
     */
    private final List<AbstractAnalysisHandler> handlers = new ArrayList<>();

    /**
     * 链头
     */
    private AbstractAnalysisHandler head;

    /**
     * 添加处理器
     *
     * @param handler 处理器
     * @return 当前责任链（支持链式调用）
     */
    public HandlerChain addHandler(AbstractAnalysisHandler handler) {
        handlers.add(handler);
        return this;
    }

    /**
     * 构建责任链
     * 将处理器列表连接成责任链
     */
    public void buildChain() {
        if (handlers.isEmpty()) {
            log.info("责任链为空，无需执行");
            return;
        }

        head = handlers.get(0);
        AbstractAnalysisHandler current = head;

        for (int i = 1; i < handlers.size(); i++) {
            current = current.setNext(handlers.get(i));
        }
    }

    /**
     * 执行责任链
     *
     * @param context 分析上下文
     */
    public void execute(AnalysisContext context) {
        if (head == null) {
            log.warn("责任链未初始化，跳过执行");
            return;
        }
        log.info("========== 开始执行责任链 ==========");
        head.handle(context);
        log.info("========== 责任链执行完成 ==========");
    }

    /**
     * 获取处理器列表
     *
     * @return 处理器列表
     */
    public List<AbstractAnalysisHandler> getHandlers() {
        return handlers;
    }

    /**
     * 清空责任链
     */
    public void clear() {
        handlers.clear();
        head = null;
    }
}
