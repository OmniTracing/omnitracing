package io.omnitracing.observation.core.semantic.log.builder;

import lombok.Data;

@Data
public class SortField {
    private String name;
    private SortField.SortDirection direction;

    public enum SortDirection {
        ASC, DESC
    }
}
