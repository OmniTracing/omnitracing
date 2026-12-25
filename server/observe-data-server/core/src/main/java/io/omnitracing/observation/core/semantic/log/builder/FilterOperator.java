package io.omnitracing.observation.core.semantic.log.builder;

import lombok.Getter;

@Getter
public enum FilterOperator {

    EQUALS("="),
    NOT_EQUALS("!="),
    NOT_MATCH("!~"),
    CONTAINS(":"),
    NOT_CONTAINS("!:"),
    GREATER_THAN(">"),
    LESS_THAN("<"),
    GREATER_THAN_EQUALS(">="),
    LESS_THAN_EQUALS("<="),
    // TODO 仅 stream filter 支持
    IN("in"),
    NOT_IN("not_in");

    private final String symbol;
    FilterOperator(String symbol) {
        this.symbol = symbol;
    }

}
