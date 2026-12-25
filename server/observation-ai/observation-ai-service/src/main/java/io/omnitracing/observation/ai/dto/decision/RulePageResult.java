package io.omnitracing.observation.ai.dto.decision;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 触发规则分页结果。
 *
 * @param <T> 记录类型
 * @since M2.0 (Story diagnosis-trigger-rule-management Phase 3)
 */
@Data
public class RulePageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 当前页记录 */
    private List<T> records;

    /** 总记录数 */
    private Long total;

    /** 当前页码 */
    private Integer pageNo;

    /** 每页条数 */
    private Integer pageSize;

    /** 总页数 */
    private Long pages;
}
