package io.omnitracing.observation.core.semantic.log.builder;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Data
public class StreamFilter implements OptionalQueryPipe {

    private List<Label> labels = new ArrayList<>();

    @Override
    public String toQueryOption() {
        if (labels.isEmpty()) return "";
        return "{" + labels.stream()
                .map(label -> String.format("%s%s\"%s\"", label.getKey(), label.getOperator(), label.getValue()))
                .collect(Collectors.joining(", ")) + "}";
    }

    @Data
    public static class Label {
        private String key;
        private String operator; // =, !=, =~, !~
        private String value;
    }

}
