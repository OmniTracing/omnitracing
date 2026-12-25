package io.omnitracing.observation.core.common.enums;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;

/**
 * @create 2025/11/19 19:25
 * @description TODO
 */
@Getter
@AllArgsConstructor
@Slf4j
public enum TimeUnitEnum {

    @JsonProperty("s")
    Second("s", "秒"),

    @JsonProperty("m")
    Minute("m", "分钟"),

    @JsonProperty("h")
    Hour("h", "小时"),

    @JsonProperty("d")
    Day("d", "天"),

    @JsonProperty("w")
    Week("w", "周")
    ;


    private final String code;
    private final String name;

    public static String getTimeCode(String name) {
        if (Strings.isEmpty(name)) {
            return "";
        }
        for (TimeUnitEnum t : TimeUnitEnum.values()) {
            if (t.name.equals(name)) {
                return t.code;
            }
        }
        return "";
    }
}
