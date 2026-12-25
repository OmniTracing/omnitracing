package io.omnitracing.observation.core.semantic.log.builder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class Pipe implements OptionalQueryPipe {

    private PipeType type;
    private Map<String, Object> params = new HashMap<>();

    @Override
    public String toQueryOption() {
        switch (type) {
            case STATS:
                return buildStatsPipe();
            case SORT:
                return buildSortPipe();
//            case LIMIT:
//                return buildLimitPipe();
//            case FIELDS:
//                return buildFieldsPipe();
//            case EXTRACT:
//                return buildExtractPipe();
            // 其他管道类型...
            default:
                throw new UnsupportedOperationException("Unsupported pipe type: " + type);
        }
    }

    private String buildStatsPipe() {
        List<String> groups = (List<String>) params.get("groupBy");
        List<StatFunction> functions = (List<StatFunction>) params.get("functions");

        String byClause = groups != null && !groups.isEmpty() ?
                " by (" + String.join(", ", groups) + ")" : "";

        String functionsClause = functions.stream()
                .map(fn -> fn.toQuery())
                .collect(Collectors.joining(", "));

        return "| stats" + byClause + " " + functionsClause;
    }

    private String buildSortPipe() {
        List<SortField> fields = (List<SortField>) params.get("fields");
        Integer limit = (Integer) params.get("limit");

        String fieldsClause = fields.stream()
                .map(f -> f.getName() + (f.getDirection() == SortField.SortDirection.DESC ? " desc" : ""))
                .collect(Collectors.joining(", "));

        String limitClause = limit != null ? " limit " + limit : "";
        return "| sort by (" + fieldsClause + ")" + limitClause;
    }

    // 其他管道构建方法...


    public class StatFunction {
        private String name; // COUNT, AVG, SUM, etc.
        private String field;
        private String alias;

        public String toQuery() {
            String functionClause;
            switch (name.toUpperCase()) {
                case "COUNT":
                    functionClause = "count()";
                    break;
                case "AVG":
                    functionClause = "avg(" + field + ")";
                    break;
                case "SUM":
                    functionClause = "sum(" + field + ")";
                    break;
                    // ...
                default:
                    throw new UnsupportedOperationException("Unsupported stat function: " + name);
            }
            return alias != null ? functionClause + " as " + alias : functionClause;
        }
    }

}
