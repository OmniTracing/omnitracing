package io.omnitracing.alerthub;

import java.util.Arrays;

/**
 * 事件总线类型枚举
 * @create 2023/12/20 15:28
 */
public enum EventTypeEnum {

    /*
     * 告警通知
     */
    NOTIFY("NOTIFY", "告警通知"),

    /*
     * 告警通知
     */
    DISPATCH("DISPATCH", "人员分派"),
    ;

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    private String code;
    private String name;

    EventTypeEnum(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public static EventTypeEnum getByCode(String code){
        return Arrays.stream(EventTypeEnum.values()).filter(t -> t.code.equals(code)).findAny().orElse(null);
    }


}
