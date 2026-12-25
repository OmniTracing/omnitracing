package io.omnitracing.observation.ai.annotation;

import java.lang.annotation.*;

/**
 * @date 2026/6/23
 * @description Handler 执行顺序注解
 * 用于标注在 AbstractAnalysisHandler 的子类上，指定执行顺序
 * 顺序值越小，越先执行
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface HandlerOrder {

    /**
     * 执行顺序，值越小越先执行
     *
     * @return 顺序值
     */
    int value() default Integer.MAX_VALUE;

    /**
     * 处理器名称（可选）
     *
     * @return 处理器名称
     */
    String name() default "";
}
