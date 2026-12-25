package io.omnitracing.alerthub.common.enums;

import java.util.Arrays;

/**
 * @create 2024/1/16 17:46
 */
public enum SeverityEnum {

    /**
     * 严重
     */
    CRITICAL("critical", "严重", 1),

    /**
     * 警告
     */
    WARNING("warning", "警告", 2),

    /**
     * 提示
     */
    INFO("info", "提示", 3),
    ;

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public int getVal() {
        return val;
    }

    private String code;
    private String name;
    private int val;

    SeverityEnum(String code, String name, int val) {
        this.code = code;
        this.name = name;
        this.val = val;
    }

    public static SeverityEnum getByCode(String code) {
        return Arrays.stream(SeverityEnum.values()).filter(t -> t.code.equals(code)).findAny().orElse(null);
    }

    public static SeverityEnum getByValue(int value) {
        return Arrays.stream(SeverityEnum.values()).filter(t -> t.val == value).findAny().orElse(null);
    }

}
