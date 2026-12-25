package io.omnitracing.observation.ai.config;

import io.omnitracing.observation.ai.handler.abst.AbstractAnalysisHandler;
import io.omnitracing.observation.ai.annotation.HandlerOrder;
import io.omnitracing.observation.ai.handler.chain.HandlerChain;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * @date 2026/6/23
 * @description Handler 自动装配配置类
 * 自动扫描带有 @HandlerOrder 注解的 Handler，并按顺序装配到 HandlerChain
 */
@Slf4j
@Configuration
public class HandlerAutoConfiguration {

    @Resource(name = "agentEventCounter")
    private io.opentelemetry.api.metrics.LongCounter agentEventCounter;

    /**
     * 创建并配置 HandlerChain Bean
     * 自动扫描所有带有 @HandlerOrder 注解的 Handler，按 order 值排序后装配到责任链
     *
     * @param applicationContext Spring 应用上下文
     * @return 配置好的 HandlerChain
     */
    @Bean
    public HandlerChain handlerChain(ApplicationContext applicationContext) {
        HandlerChain chain = new HandlerChain();
        List<AbstractAnalysisHandler> orderedHandlers = new ArrayList<>();
        Map<String, AbstractAnalysisHandler> handlerBeans = applicationContext.getBeansOfType(AbstractAnalysisHandler.class);

        handlerBeans.forEach((beanName, handler) -> {
            HandlerOrder annotation = handler.getClass().getAnnotation(HandlerOrder.class);
            if (annotation != null) {
                handler.setAgentEventCounter(agentEventCounter);
                orderedHandlers.add(handler);
                log.info("发现 Handler: {}, 顺序: {}, 名称: {}",
                        handler.getClass().getSimpleName(),
                        annotation.value(),
                        annotation.name());
            } else {
                log.warn("Handler: {} 未标注 @HandlerOrder 注解，将被忽略", handler.getClass().getSimpleName());
            }
        });

        orderedHandlers.sort(Comparator.comparingInt(handler -> {
            HandlerOrder annotation = handler.getClass().getAnnotation(HandlerOrder.class);
            return annotation.value();
        }));

        // 将排序后的 Handler 添加到责任链
        orderedHandlers.forEach(chain::addHandler);

        log.info("========== HandlerChain 初始化完成 ==========");
        log.info("共加载 {} 个 Handler", orderedHandlers.size());
        for (int i = 0; i < orderedHandlers.size(); i++) {
            AbstractAnalysisHandler handler = orderedHandlers.get(i);
            HandlerOrder annotation = handler.getClass().getAnnotation(HandlerOrder.class);
            log.info("执行顺序 {}: {} (order={}, name={})",
                    i + 1,
                    handler.getClass().getSimpleName(),
                    annotation.value(),
                    annotation.name());
        }
        log.info("========== HandlerChain 初始化完成 ==========");

        // 构建责任链
        chain.buildChain();
        return chain;
    }
}