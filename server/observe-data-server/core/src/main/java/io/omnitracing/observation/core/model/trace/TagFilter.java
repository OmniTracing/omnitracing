package io.omnitracing.observation.core.model.trace;

import lombok.Data;

import java.util.List;

/**
 * @create 2026/4/2
 * @description Trace 查询的 tag 过滤条件
 */
@Data
public class TagFilter {

    /**
     * tag 名称
     */
    private String name;

    /**
     * tag 值列表（支持多值匹配）
     */
    private List<String> values;
}
