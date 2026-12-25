package io.omnitracing.observation.datacollector.web.common.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 * Paas指标使用类型, 区分job、调用图
 */
@Getter
public enum PaasMetricUsageTypeEnum {

    /**
     * 定时任务拉取
     */
    JOB("JOB", "定时任务"),

    /**
     * 拓扑图
     */
    TOPOLOGY("TOPOLOGY", "拓扑图"),

    /**
     * 指标看板
     */
    DASHBOARD("DASHBOARD", "指标看板"),

    ;

    private String code;
    private String name;

    PaasMetricUsageTypeEnum(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public static PaasMetricUsageTypeEnum getByType(String type) {
        return Arrays.stream(PaasMetricUsageTypeEnum.values()).filter(t -> t.code.equals(type)).findAny().orElse(null);
    }

}
