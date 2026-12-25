package io.omnitracing.alerthub.anno;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 事件订阅者方法组件，作用于方法上面
 *
 * @create 2023/12/25 14:42
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD})
public @interface EventBusListenerAnno {

    /**
     * 排序
     * @return
     */
    int order() default Integer.MAX_VALUE;

    /**
     * 异步触发
     * @return
     */
    boolean async() default false;

}
