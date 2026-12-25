package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.common.util.match.MatchConditionOperEnum;
import io.omnitracing.common.util.match.MatchConditionUtils;
import io.omnitracing.observation.ai.dto.decision.MatchCondition;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 规则字段目录:注册 {@code RuleConditionEvaluator.toFlatMap(IncidentAnalysisDTO)} 实际填充的字段,
 * 供 Controller 校验和前端元数据展示使用。
 *
 * <p>取代 {@code RuleConditionEvaluator.SUPPORTED_FIELDS} 静态集合作为触发规则字段校验的唯一真相来源。
 * labels 用 {@code labels.<key>} 前缀匹配,视为自定义键模式。</p>
 *
 * @since M2.0 (Story diagnosis-trigger-rule-management Phase 1)
 */
@Component
public class RuleFieldCatalog {

    /** labels 自定义键前缀 */
    static final String LABELS_PREFIX = "labels.";

    /** labels 通配符 key */
    static final String LABELS_WILDCARD = "labels.*";

    private final Map<String, RuleFieldDescriptor> fieldMap = new LinkedHashMap<>();
    private final Set<String> builtinFieldKeys = new HashSet<>();

    public RuleFieldCatalog() {
        register("incidentId", "故障ID", ValueType.STRING,
                operators("IN", "NOT_IN"), 1, true, false);
        register("title", "故障标题", ValueType.STRING,
                operators("IN", "NOT_IN"), 1, true, false);
        register("severity", "严重程度", ValueType.ENUM,
                operators("IN", "NOT_IN"), 1, true, false);
        register("description", "故障描述", ValueType.STRING,
                operators("IN", "NOT_IN"), 1, true, false);
        register("eventTime", "事件时间", ValueType.NUMBER,
                operators("GREATER_THAN", "GREATER_THAN_OR_EQUAL_TO", "LESS_THAN", "LESS_THAN_OR_EQUAL_TO"),
                1, false, false);
        register("groupId", "业务组ID", ValueType.STRING,
                operators("IN", "NOT_IN"), 1, true, false);
        register("groupName", "业务组名称", ValueType.STRING,
                operators("IN", "NOT_IN"), 1, true, false);
        register(LABELS_WILDCARD, "自定义标签", ValueType.STRING,
                operators("IN", "NOT_IN"), 1, true, true);
    }

    private void register(String key, String label, ValueType valueType,
                          Set<String> allowedOperators, int minValues,
                          boolean multiple, boolean customKey) {
        RuleFieldDescriptor desc = RuleFieldDescriptor.builder()
                .key(key)
                .label(label)
                .valueType(valueType)
                .allowedOperators(Collections.unmodifiableSet(allowedOperators))
                .minValues(minValues)
                .multiple(multiple)
                .customKey(customKey)
                .build();
        fieldMap.put(key, desc);
        if (!customKey) {
            builtinFieldKeys.add(key);
        }
    }

    private static Set<String> operators(String... ops) {
        return new HashSet<>(Arrays.asList(ops));
    }

    /**
     * 返回所有已注册字段描述符(含 labels.* 通配符)。
     */
    public List<RuleFieldDescriptor> getFields() {
        return new ArrayList<>(fieldMap.values());
    }

    /**
     * 按 key 查找字段描述符。labels.xxx 前缀返回 labels.* 描述符。
     *
     * @param key 字段名
     * @return 描述符;未注册返回 null
     */
    public RuleFieldDescriptor getField(String key) {
        if (key == null) {
            return null;
        }
        if (fieldMap.containsKey(key)) {
            return fieldMap.get(key);
        }
        if (key.startsWith(LABELS_PREFIX)) {
            return fieldMap.get(LABELS_WILDCARD);
        }
        return null;
    }

    /**
     * 判断字段是否受支持(内置字段或 labels.* 前缀)。
     */
    public boolean isSupportedField(String key) {
        if (key == null) {
            return false;
        }
        if (builtinFieldKeys.contains(key)) {
            return true;
        }
        return !LABELS_WILDCARD.equals(key)
                && key.startsWith(LABELS_PREFIX)
                && key.length() > LABELS_PREFIX.length();
    }

    /**
     * 判断字段+算子组合是否受支持。
     *
     * @param key  字段名
     * @param oper 算子名(common MatchConditionOperEnum name)
     */
    public boolean isSupportedOperator(String key, String oper) {
        RuleFieldDescriptor desc = getField(key);
        if (desc == null || oper == null) {
            return false;
        }
        return desc.getAllowedOperators().contains(oper.toUpperCase());
    }

    /**
     * 使用字段目录定义对单个条件求值。缺失字段始终不匹配；NUMBER 字段按数值而非字符串比较。
     */
    public boolean matches(Map<String, String> dataMap, MatchCondition condition) {
        if (dataMap == null || condition == null || condition.getKey() == null
                || condition.getOper() == null || condition.getVals() == null
                || condition.getVals().isEmpty()) {
            return false;
        }
        String actualValue = dataMap.get(condition.getKey());
        if (actualValue == null) {
            return false;
        }

        RuleFieldDescriptor descriptor = getField(condition.getKey());
        String operator = condition.getOper().trim().toUpperCase();
        if (descriptor != null && !descriptor.getAllowedOperators().contains(operator)) {
            return false;
        }
        if (descriptor != null && descriptor.getValueType() == ValueType.NUMBER) {
            return matchesNumber(actualValue, operator, condition.getVals());
        }

        try {
            MatchConditionOperEnum oper = MatchConditionOperEnum.valueOf(operator);
            io.omnitracing.common.util.match.MatchCondition commonCondition =
                    new io.omnitracing.common.util.match.MatchCondition(
                            condition.getKey(), oper, condition.getVals());
            return MatchConditionUtils.doMatch(dataMap, commonCondition);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private boolean matchesNumber(String actualValue, String operator, List<String> expectedValues) {
        if (expectedValues.size() != 1 || expectedValues.get(0) == null) {
            return false;
        }
        try {
            BigDecimal actual = new BigDecimal(actualValue.trim());
            BigDecimal expected = new BigDecimal(expectedValues.get(0).trim());
            int comparison = actual.compareTo(expected);
            switch (operator) {
                case "GREATER_THAN":
                    return comparison > 0;
                case "GREATER_THAN_OR_EQUAL_TO":
                    return comparison >= 0;
                case "LESS_THAN":
                    return comparison < 0;
                case "LESS_THAN_OR_EQUAL_TO":
                    return comparison <= 0;
                default:
                    return false;
            }
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    /**
     * 返回字段目录元数据(供 /meta 端点或前端展示)。
     */
    public List<RuleFieldDescriptor> getMetadata() {
        return getFields();
    }

    // ---------- 内部类型 ----------

    /**
     * 字段值类型。
     */
    public enum ValueType {
        /** 字符串 */
        STRING,
        /** 枚举(如 severity) */
        ENUM,
        /** 数值(如时间戳、ID) */
        NUMBER
    }

    /**
     * 字段描述符。
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RuleFieldDescriptor implements Serializable {

        private static final long serialVersionUID = 1L;

        /** 字段名(如 severity / labels.*) */
        private String key;
        /** 中文标签 */
        private String label;
        /** 值类型 */
        private ValueType valueType;
        /** 允许的算子集合(common MatchConditionOperEnum name) */
        private Set<String> allowedOperators;
        /** 最小值数量 */
        private int minValues;
        /** 是否允许多值 */
        private boolean multiple;
        /** 是否自定义键(labels.* 模式) */
        private boolean customKey;
    }
}
