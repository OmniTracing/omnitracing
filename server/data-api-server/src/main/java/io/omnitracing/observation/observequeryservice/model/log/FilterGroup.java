package io.omnitracing.observation.observequeryservice.model.log;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 结构化过滤条件组（支持 AND / OR 逻辑与多层嵌套）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FilterGroup implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 逻辑关系: AND 或 OR，默认为 AND
     */
    @Builder.Default
    private LogicalOperator logical = LogicalOperator.AND;

    /**
     * 当前组下的字段条件列表
     */
    private List<FieldFilter> filters;

    /**
     * 嵌套子条件组（支持复杂布尔树如 (A AND B) OR (C AND D)）
     */
    private List<FilterGroup> groups;
}
