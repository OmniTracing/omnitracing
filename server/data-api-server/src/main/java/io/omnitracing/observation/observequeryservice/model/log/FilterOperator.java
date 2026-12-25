package io.omnitracing.observation.observequeryservice.model.log;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.util.Arrays;
import java.util.List;

/**
 * 结构化字段过滤操作符
 */
@Getter
public enum FilterOperator {

    EQUALS("=", "EQ"),
    NOT_EQUALS("!=", "NE"),
    IN("IN"),
    NOT_IN("NOT_IN"),
    CONTAINS("CONTAINS", "LIKE"),
    NOT_CONTAINS("NOT_CONTAINS"),
    REGEX("REGEX");

    private final String symbol;
    private final List<String> aliases;

    FilterOperator(String symbol, String... aliases) {
        this.symbol = symbol;
        this.aliases = Arrays.asList(aliases);
    }

    @JsonValue
    public String getSymbol() {
        return symbol;
    }

    @JsonCreator
    public static FilterOperator from(String value) {
        if (value == null || value.trim().isEmpty()) {
            return EQUALS;
        }
        String upper = value.trim().toUpperCase();
        for (FilterOperator op : values()) {
            if (op.symbol.equalsIgnoreCase(upper) || op.name().equalsIgnoreCase(upper)) {
                return op;
            }
            for (String alias : op.aliases) {
                if (alias.equalsIgnoreCase(upper)) {
                    return op;
                }
            }
        }
        return EQUALS;
    }
}
