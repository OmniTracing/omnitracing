package io.omnitracing.observation.observequeryservice.model.log;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 结构化字段过滤器
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FieldFilter implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 字段名称（如 trace_id, span_id, severity, level, ret_code, uri 等）
     */
    private String field;

    /**
     * 操作符:
     * "=" (精确相等), "!=" (不等于)
     * "IN" (包含于集合), "NOT_IN" (不在集合中)
     * "CONTAINS" / "LIKE" (包含短语), "REGEX" (正则匹配)
     */
    @Builder.Default
    private FilterOperator operator = FilterOperator.EQUALS;

    /**
     * 匹配值：单值为 String/Number/Boolean，IN/NOT_IN 操作符时可为 List/数组 或逗号分隔字符串
     */
    private Object value;
}
