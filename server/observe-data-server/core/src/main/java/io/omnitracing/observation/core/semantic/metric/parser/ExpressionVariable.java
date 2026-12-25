package io.omnitracing.observation.core.semantic.metric.parser;

import lombok.Data;

import java.util.HashSet;
import java.util.Set;

/**
 * @create 2025/11/6 15:48
 * @description TODO
 */
@Data
public class ExpressionVariable {
    private Set<Integer> subQueryMetricIndex;

    private Set<Long> variableMetricId;

    public ExpressionVariable(){
        this.variableMetricId = new HashSet<>();
        this.subQueryMetricIndex = new HashSet<>();
    }

}
