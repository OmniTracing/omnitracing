package io.omnitracing.observation.ai.dto.decision;

import lombok.Getter;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 策略类型。
 *
 * <p>{@link #TRIGGER_RULE} 表示诊断触发规则，action=skip 跳过，
 * action=proceed 触发。</p>
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 * @since M1.7 重命名语义:RULE→TRIGGER_RULE
 */
@Getter
public enum PolicyType {

    TRIGGER_RULE("TRIGGER_RULE", "诊断触发规则");

    private final String code;
    private final String desc;

    PolicyType(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    private static final Set<String> CODE_SET = Arrays.stream(values())
            .map(PolicyType::getCode)
            .collect(Collectors.toSet());

    public static boolean isValid(String code) {
        return code != null && CODE_SET.contains(code);
    }

    public static PolicyType of(String code) {
        for (PolicyType type : values()) {
            if (type.code.equalsIgnoreCase(code)) {
                return type;
            }
        }
        return null;
    }
}
