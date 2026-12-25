package io.omnitracing.alerthub.common.constants;

/**
 * 告警事件常量
 * @create 2024/6/27 19:44
 */
public class AlertEventConstants {

    /**
     * 服务名
     */
    public static final String SERVICE_NAME = "service_name";

    /**
     * 索引名
     */
    public static final String INDEX_NAME = "index_name";

    /**
     * 静默规则id
     */
    public static final String SILENCE_RULE_ID = "silence_rule_id";

    /**
     * 抖动收敛标记, true: 触发抖动收敛(屏蔽通知), false: 未收敛
     */
    public static final String FLAPPING_CONVERGE = "flapping_converge";
}
