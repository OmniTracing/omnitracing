package io.omnitracing.common.util.match;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 条件匹配工具：判断一个字段 map 是否同时满足给定的全部条件。
 *
 * <p>PROVISIONAL：原内部基础库 {@code legacy internal common-util} 的本地替身
 * （该制品不在外网 Maven 仓库）。语义按调用方用例反推：</p>
 * <ul>
 *   <li>全部条件为 AND 关系；空条件视为不命中（保守，避免无规则时放行一切告警）。</li>
 *   <li>字段缺失视为不命中。</li>
 *   <li>IN / NOT_IN 做字符串等值比较。</li>
 *   <li>数值类算子尝试按 BigDecimal 比较，非数值则视为不命中。</li>
 * </ul>
 */
public final class MatchConditionUtils {

    private MatchConditionUtils() {
    }

    /**
     * @param fields     字段名 → 值
     * @param conditions 需要同时满足的条件
     * @return 是否全部命中
     */
    public static boolean doMatch(Map<String, ?> fields, MatchCondition... conditions) {
        if (fields == null || conditions == null || conditions.length == 0) {
            return false;
        }
        for (MatchCondition condition : conditions) {
            if (!matchOne(fields, condition)) {
                return false;
            }
        }
        return true;
    }

    private static boolean matchOne(Map<String, ?> fields, MatchCondition condition) {
        if (condition == null || condition.getKey() == null) {
            return false;
        }
        Object actual = fields.get(condition.getKey());
        if (actual == null) {
            return false;
        }
        String actualStr = String.valueOf(actual);
        MatchConditionOperEnum oper = condition.getOper();
        if (oper == null) {
            return false;
        }

        switch (oper) {
            case IN:
                return condition.getVals() != null && condition.getVals().contains(actualStr);
            case NOT_IN:
                return condition.getVals() == null || !condition.getVals().contains(actualStr);
            case GREATER_THAN:
            case GREATER_THAN_OR_EQUAL_TO:
            case LESS_THAN:
            case LESS_THAN_OR_EQUAL_TO:
                return compareNumeric(oper, actualStr, condition.getVals());
            default:
                return false;
        }
    }

    private static boolean compareNumeric(MatchConditionOperEnum oper, String actual, java.util.List<String> vals) {
        if (vals == null || vals.isEmpty()) {
            return false;
        }
        BigDecimal left;
        BigDecimal right;
        try {
            left = new BigDecimal(actual);
            right = new BigDecimal(vals.get(0));
        } catch (NumberFormatException e) {
            return false;
        }
        int cmp = left.compareTo(right);
        switch (oper) {
            case GREATER_THAN:
                return cmp > 0;
            case GREATER_THAN_OR_EQUAL_TO:
                return cmp >= 0;
            case LESS_THAN:
                return cmp < 0;
            case LESS_THAN_OR_EQUAL_TO:
                return cmp <= 0;
            default:
                return false;
        }
    }

}
