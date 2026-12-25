package io.omnitracing.alerthub;

import java.util.Arrays;

public enum StatusEnum {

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

    /**
     * 恢复
     */
    OK("ok", "恢复", 0),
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

    StatusEnum(String code, String name, int val) {
        this.code = code;
        this.name = name;
        this.val = val;
    }

    public static StatusEnum getByCode(String code) {
        return Arrays.stream(StatusEnum.values()).filter(t -> t.code.equals(code)).findAny().orElse(null);
    }

    public static StatusEnum getByValue(int value) {
        return Arrays.stream(StatusEnum.values()).filter(t -> t.val == value).findAny().orElse(null);
    }

}
