package io.omnitracing.observation.core.semantic.log.builder;

import lombok.Data;

import java.util.List;
import java.util.stream.Collectors;

@Data
public class FieldFilter implements OptionalQueryPipe {

    private String field;
    private FilterOperator operator;
    private String value;
    private List<String> values;

    @Override
    public String toQueryOption() {
        if (operator == FilterOperator.IN || operator == FilterOperator.NOT_IN) {
            return String.format("%s:%s(%s)",
                    field,
                    operator == FilterOperator.NOT_IN ? "not_in" : "in",
                    values.stream().map(v -> "\"" + escapeValue(v) + "\"").collect(Collectors.joining(", ")));
        } else if (operator == FilterOperator.CONTAINS || operator == FilterOperator.NOT_CONTAINS) {
            return String.format("%s%s\"%s\"", field, operator.getSymbol(), escapeValue(value));
        } else if (operator == FilterOperator.EQUALS || operator == FilterOperator.NOT_EQUALS) {
            return String.format("%s%s=\"%s\"", field, operator.getSymbol(), escapeValue(value));
        } else {
            return String.format("%s%s%s", field, operator.getSymbol(), value);
        }
    }

    private String escapeValue(String value) {
        return value.replace("\"", "\\\"");
    }
}
