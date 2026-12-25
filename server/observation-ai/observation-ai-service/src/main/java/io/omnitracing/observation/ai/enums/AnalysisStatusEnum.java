package io.omnitracing.observation.ai.enums;

/**
 * 故障分析状态枚举
 * 状态码与数据库存储值一致：PENDING/RUNNING/DONE/FAILED/CANCELLED/LIMITED/SKIPPED/DEGRADED
 *
 * @date 2026/6/30
 */
public enum AnalysisStatusEnum {

    /** 待处理 */
    PENDING("PENDING", "待处理"),

    /** 运行中 */
    RUNNING("RUNNING", "运行中"),

    /** 已完成 */
    DONE("DONE", "已完成"),

    /** 失败 */
    FAILED("FAILED", "失败"),

    /** 用户主动取消 */
    CANCELLED("CANCELLED", "已取消"),

    /** 达到限制/被限流 */
    LIMITED("LIMITED", "被限制"),

    /** 跳过(规则命中 skip 或前置条件不满足) */
    SKIPPED("SKIPPED", "已跳过"),

    /** 降级(熔断器打开,服务降级) */
    DEGRADED("DEGRADED", "已降级");

    private final String code;
    private final String desc;

    AnalysisStatusEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    /**
     * 根据状态码获取对应枚举
     */
    public static AnalysisStatusEnum fromCode(String code) {
        for (AnalysisStatusEnum e : values()) {
            if (e.code.equals(code)) {
                return e;
            }
        }
        return null;
    }

    /**
     * 根据状态码判断是否为终态（DONE/FAILED/CANCELLED/LIMITED/SKIPPED/DEGRADED）
     */
    public static boolean isFinalStatus(String code) {
        return DONE.getCode().equals(code)
                || FAILED.getCode().equals(code)
                || CANCELLED.getCode().equals(code)
                || LIMITED.getCode().equals(code)
                || SKIPPED.getCode().equals(code)
                || DEGRADED.getCode().equals(code);
    }
}
