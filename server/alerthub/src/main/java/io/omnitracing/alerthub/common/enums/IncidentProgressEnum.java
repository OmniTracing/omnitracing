package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.Optional;

/**
 * @create 2024/1/18 11:23
 * @description 故障处理状态枚举
 */
@AllArgsConstructor
@Getter
public enum IncidentProgressEnum {

    /**
     * 触发
     */
    TRIGGERED("triggered", "触发"),

    /**
     * 屏蔽
     */
    SHIELD("shield", "shield"),

    /**
     * 警告
     */
    PROCESSING("processing", "处理中"),

    /**
     * 提示
     */
    CLOSED("closed", "关闭"),

    /**
     * ai分析
     */
    AI_ANALYSIS("ai_analysis", "ai分析"),

    ;

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    private String code;
    private String name;

    public static IncidentProgressEnum match(String code) {
        if (StringUtils.isEmpty(code)) {
            return null;
        }
        Optional<IncidentProgressEnum> optional = Arrays.stream(IncidentProgressEnum.values()).filter(item -> code.startsWith(item.getCode())).findFirst();
        return optional.isPresent() ? optional.get() : null;
    }

}
