package io.omnitracing.observation.ai.dto.decision;

import lombok.Getter;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 条件行之间的逻辑关系。
 *
 * <p>本期仅支持单层 AND/OR,不支持嵌套分组。</p>
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
@Getter
public enum LogicOp {

    AND("AND"),
    OR("OR");

    private final String code;

    LogicOp(String code) {
        this.code = code;
    }

    private static final Set<String> CODE_SET = Arrays.stream(values())
            .map(LogicOp::getCode)
            .collect(Collectors.toSet());

    public static boolean isValid(String code) {
        return code != null && CODE_SET.contains(code.toUpperCase());
    }

    public static LogicOp of(String code) {
        if (code == null) {
            return null;
        }
        for (LogicOp op : values()) {
            if (op.code.equalsIgnoreCase(code)) {
                return op;
            }
        }
        return null;
    }
}
