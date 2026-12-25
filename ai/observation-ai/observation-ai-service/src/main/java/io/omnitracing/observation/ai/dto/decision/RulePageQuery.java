package io.omnitracing.observation.ai.dto.decision;

import lombok.Data;

import java.io.Serializable;

/**
 * 触发规则分页查询参数。
 *
 * @since M2.0 (Story diagnosis-trigger-rule-management Phase 3)
 */
@Data
public class RulePageQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 名称模糊匹配 */
    private String keyword;

    /** 启用状态过滤 */
    private Boolean enabled;

    /** 动作过滤(skip/proceed) */
    private String action;

    /** 页码,从 1 开始 */
    private Integer pageNo = 1;

    /** 每页条数,默认 20 */
    private Integer pageSize = 20;
}
