package io.omnitracing.observation.ai.dto.decision;

import io.omnitracing.common.base.exception.BaseExceptionCode;
import io.omnitracing.common.base.exception.BusinessException;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 规则数据规范化工具:对 action / logicOp / condition 进行 trim、大小写归一、去重。
 *
 * <p>纯静态方法,不持有状态。供 {@code DiagnosisRuleManagementServiceImpl} 在写入前调用。</p>
 *
 * @since M2.0 (Story diagnosis-trigger-rule-management Phase 1)
 */
public final class RuleNormalizer {

    private static final Set<String> VALID_ACTIONS = new HashSet<>(java.util.Arrays.asList("skip", "proceed"));

    private RuleNormalizer() {
    }

    /**
     * 规范化 action:trim + 小写,校验 skip/proceed。
     *
     * @param action 原始 action
     * @return 规范化后的 action(skip / proceed)
     * @throws BusinessException 非法 action
     */
    public static String normalizeAction(String action) {
        if (action == null) {
            return null;
        }
        String normalized = action.trim().toLowerCase();
        if (!VALID_ACTIONS.contains(normalized)) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(),
                    "invalid action: " + action + ", allowed: skip/proceed");
        }
        return normalized;
    }

    /**
     * 规范化 logicOp:trim + 大写,校验 AND/OR。
     *
     * @param logicOp 原始 logicOp
     * @return 规范化后的 logicOp(AND / OR)
     * @throws BusinessException 非法 logicOp
     */
    public static String normalizeLogicOp(String logicOp) {
        if (logicOp == null) {
            return null;
        }
        String normalized = logicOp.trim().toUpperCase();
        if (!LogicOp.isValid(normalized)) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(),
                    "invalid logicOp: " + logicOp + ", allowed: AND/OR");
        }
        return normalized;
    }

    /**
     * 规范化单个条件:trim key,大写 oper,vals 去重去 null。
     *
     * @param condition 原始条件
     * @return 规范化后的条件;入参 null 返回 null
     */
    public static PolicyConditionRequest normalizeCondition(PolicyConditionRequest condition) {
        if (condition == null) {
            return null;
        }
        PolicyConditionRequest normalized = new PolicyConditionRequest();
        normalized.setKey(condition.getKey() == null ? null : condition.getKey().trim());
        normalized.setOper(condition.getOper() == null ? null : condition.getOper().trim().toUpperCase());
        if (condition.getVals() != null) {
            List<String> deduped = condition.getVals().stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .distinct()
                    .collect(Collectors.toList());
            normalized.setVals(deduped);
        }
        return normalized;
    }

    /**
     * 批量规范化条件列表。
     *
     * @param conditions 原始条件列表
     * @return 规范化后的条件列表;入参 null 返回 null
     */
    public static List<PolicyConditionRequest> normalizeConditions(List<PolicyConditionRequest> conditions) {
        if (conditions == null) {
            return null;
        }
        return conditions.stream()
                .map(RuleNormalizer::normalizeCondition)
                .collect(Collectors.toList());
    }

    /**
     * 判断条件组是否为「匹配全部」(logicOp==AND 且条件列表为空)。
     *
     * @param group 条件组
     * @return true 表示恒真匹配
     */
    public static boolean isMatchAll(ConditionGroup group) {
        if (group == null) {
            return false;
        }
        boolean isAnd = group.getLogicOp() == LogicOp.AND;
        boolean isEmpty = group.getConditions() == null || group.getConditions().isEmpty();
        return isAnd && isEmpty;
    }

    /**
     * 将条件组转换为「匹配全部」(AND + 空条件)。
     *
     * @param group 原条件组
     * @return 匹配全部的条件组;入参 null 返回 null
     */
    public static ConditionGroup toMatchAll(ConditionGroup group) {
        if (group == null) {
            return null;
        }
        if (isMatchAll(group)) {
            return group;
        }
        return ConditionGroup.builder()
                .logicOp(LogicOp.AND)
                .conditions(Collections.emptyList())
                .build();
    }

    /**
     * 构建人类可读的条件摘要。
     *
     * <p>示例:"严重程度 属于 critical 且 标题 属于 INC"</p>
     *
     * @param group 条件组
     * @return 摘要字符串;空组返回"匹配全部"
     */
    public static String buildConditionSummary(ConditionGroup group) {
        if (group == null) {
            return "";
        }
        if (isMatchAll(group)) {
            return "匹配全部";
        }
        List<MatchCondition> conditions = group.getConditions();
        if (conditions == null || conditions.isEmpty()) {
            return "匹配全部";
        }
        String sep = group.getLogicOp() == LogicOp.OR ? " 或 " : " 且 ";
        return conditions.stream()
                .filter(Objects::nonNull)
                .map(RuleNormalizer::summarizeCondition)
                .filter(s -> s != null && !s.isEmpty())
                .collect(Collectors.joining(sep));
    }

    private static String summarizeCondition(MatchCondition c) {
        if (c == null) {
            return null;
        }
        String key = c.getKey();
        String oper = operDesc(c.getOper());
        List<String> vals = c.getVals();
        String valStr = (vals == null || vals.isEmpty()) ? "" : String.join(",", vals);
        return key + " " + oper + " " + valStr;
    }

    private static String operDesc(String oper) {
        if (oper == null) {
            return "";
        }
        switch (oper) {
            case "IN":
                return "属于";
            case "NOT_IN":
                return "不属于";
            case "GREATER_THAN":
                return "大于";
            case "GREATER_THAN_OR_EQUAL_TO":
                return "大于等于";
            case "LESS_THAN":
                return "小于";
            case "LESS_THAN_OR_EQUAL_TO":
                return "小于等于";
            default:
                return oper;
        }
    }

    /**
     * 生成策略条件的可比较签名:logicOp + sorted(condition(key, oper, sorted(unique(vals))))。
     *
     * <p>用于检测重复策略或变更前后比较条件是否一致。</p>
     *
     * @param policy 策略
     * @return 签名字符串
     */
    public static String normalizeSignature(DiagnosisPolicy policy) {
        if (policy == null || policy.getConditionGroup() == null) {
            return "";
        }
        ConditionGroup group = policy.getConditionGroup();
        StringBuilder sb = new StringBuilder();
        sb.append(group.getLogicOp() == null ? "AND" : group.getLogicOp().getCode());

        List<MatchCondition> conditions = group.getConditions();
        if (conditions == null || conditions.isEmpty()) {
            return sb.append("|").toString();
        }

        List<String> parts = conditions.stream()
                .filter(Objects::nonNull)
                .map(c -> {
                    List<String> vals = c.getVals() == null
                            ? Collections.emptyList()
                            : c.getVals().stream()
                                    .filter(Objects::nonNull)
                                    .distinct()
                                    .sorted()
                                    .collect(Collectors.toList());
                    return c.getKey() + ":" + c.getOper() + ":" + String.join(",", vals);
                })
                .sorted()
                .collect(Collectors.toList());

        sb.append("|").append(String.join(";", parts));
        return sb.toString();
    }
}
