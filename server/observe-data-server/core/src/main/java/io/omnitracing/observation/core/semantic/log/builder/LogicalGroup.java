package io.omnitracing.observation.core.semantic.log.builder;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class LogicalGroup {

    private LogicalOperator operator;
    private List<FieldFilter> filters = new ArrayList<>();
    private List<LogicalGroup> groups = new ArrayList<>();

    public String toLogsQL() {
        List<String> filterExprs = new ArrayList<>();
        for (FieldFilter filter : filters) {
            filterExprs.add(filter.toQueryOption());
        }
        for (LogicalGroup group : groups) {
            filterExprs.add(group.toLogsQL());
        }

        if (operator == LogicalOperator.NOT) {
            return String.format("NOT (%s)", String.join(" ", filterExprs));
        } else {
            String operatorStr = operator == LogicalOperator.AND ? " AND " : " OR ";
            return filterExprs.size() > 1 ?
                    "(" + String.join(operatorStr, filterExprs) + ")" :
                    String.join(operatorStr, filterExprs);
        }
    }

}
