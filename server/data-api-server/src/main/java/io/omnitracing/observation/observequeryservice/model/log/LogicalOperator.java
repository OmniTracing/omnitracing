package io.omnitracing.observation.observequeryservice.model.log;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/**
 * 结构化查询逻辑连接符
 */
@Getter
public enum LogicalOperator {

    AND("AND"),
    OR("OR");

    private final String symbol;

    LogicalOperator(String symbol) {
        this.symbol = symbol;
    }

    @JsonValue
    public String getSymbol() {
        return symbol;
    }

    @JsonCreator
    public static LogicalOperator from(String value) {
        if (value == null || value.trim().isEmpty()) {
            return AND;
        }
        return "OR".equalsIgnoreCase(value.trim()) ? OR : AND;
    }
}
