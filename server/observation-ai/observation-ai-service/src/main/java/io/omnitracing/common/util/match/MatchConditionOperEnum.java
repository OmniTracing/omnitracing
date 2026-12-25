package io.omnitracing.common.util.match;

/**
 * 条件算子。
 *
 * <p>PROVISIONAL：本类是原内部基础库 {@code legacy internal common-util} 的本地替身
 * （该制品不在外网 Maven 仓库）。取值集合按观测 ai 与 data-collector 的实际用例反推，
 * 语义与原实现一致；后续 {@code libs/java/omni-common} 落地后应替换掉。</p>
 */
public enum MatchConditionOperEnum {

    /** 命中任意一个期望值 */
    IN,

    /** 不命中任何期望值 */
    NOT_IN,

    /** 数值大于 */
    GREATER_THAN,

    /** 数值大于等于 */
    GREATER_THAN_OR_EQUAL_TO,

    /** 数值小于 */
    LESS_THAN,

    /** 数值小于等于 */
    LESS_THAN_OR_EQUAL_TO
}
