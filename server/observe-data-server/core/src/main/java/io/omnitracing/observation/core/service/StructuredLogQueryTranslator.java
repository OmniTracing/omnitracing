package io.omnitracing.observation.core.service;

import io.omnitracing.observation.core.web.request.LogQueryRequest;
import io.omnitracing.observation.core.web.request.LogStructuredQueryRequest;
import io.omnitracing.observation.core.web.request.LogStructuredQueryRequest.FieldFilter;
import io.omnitracing.observation.core.web.request.LogStructuredQueryRequest.FilterGroup;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Translates structured log query requests into VictoriaLogs LogsQL expressions.
 */
public final class StructuredLogQueryTranslator {

    private StructuredLogQueryTranslator() {
    }

    public static LogQueryRequest toLogQueryRequest(LogStructuredQueryRequest req) {
        LogQueryRequest target = new LogQueryRequest();
        target.setQuery(buildLogsQl(req));
        target.setStart(req.getStart());
        target.setEnd(req.getEnd());
        target.setLimit(req.getLimit() > 0 ? req.getLimit() : 50);
        target.setOffset(Math.max(req.getOffset(), 0));
        target.setSortType(req.getSortType());
        return target;
    }

    public static String buildLogsQl(LogStructuredQueryRequest req) {
        List<String> clauses = new ArrayList<>();
        appendExact(clauses, "service.name", req.getServiceName());
        appendExact(clauses, "service.namespace", req.getNamespace());
        appendExact(clauses, "service.instance.id", req.getInstanceId());
        String groupExpr = translateGroup(req.getFilterGroup());
        if (StringUtils.hasText(groupExpr)) {
            clauses.add(groupExpr);
        }
        if (StringUtils.hasText(req.getQuery())) {
            clauses.add(req.getQuery().trim());
        }
        return clauses.isEmpty() ? "*" : String.join(" AND ", clauses);
    }

    private static void appendExact(List<String> clauses, String field, String value) {
        if (StringUtils.hasText(value)) {
            clauses.add(field + ":\"" + escapeValue(value.trim()) + "\"");
        }
    }

    private static String translateGroup(FilterGroup group) {
        if (group == null) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        collectFilters(group.getFilters(), parts);
        collectChildGroups(group.getGroups(), parts);
        if (parts.isEmpty()) {
            return "";
        }
        String op = "OR".equalsIgnoreCase(group.getLogical()) ? " OR " : " AND ";
        return parts.size() == 1 ? parts.get(0) : "(" + String.join(op, parts) + ")";
    }

    private static void collectFilters(List<FieldFilter> filters, List<String> parts) {
        if (CollectionUtils.isEmpty(filters)) {
            return;
        }
        for (FieldFilter filter : filters) {
            addIfNonBlank(parts, translateFilter(filter));
        }
    }

    private static void collectChildGroups(List<FilterGroup> groups, List<String> parts) {
        if (CollectionUtils.isEmpty(groups)) {
            return;
        }
        for (FilterGroup child : groups) {
            addIfNonBlank(parts, translateGroup(child));
        }
    }

    private static void addIfNonBlank(List<String> target, String value) {
        if (StringUtils.hasText(value)) {
            target.add(value);
        }
    }

    private static String translateFilter(FieldFilter filter) {
        if (filter == null || !StringUtils.hasText(filter.getField()) || filter.getValue() == null) {
            return "";
        }
        String field = filter.getField().trim();
        String op = filter.getOperator() == null ? "EQUALS" : filter.getOperator().trim().toUpperCase(Locale.ROOT);
        return switch (op) {
            case "NOT_EQUALS", "!=" -> "NOT " + field + ":\"" + escapeValue(String.valueOf(filter.getValue())) + "\"";
            case "IN" -> buildSetExpr(field, filter.getValue(), false);
            case "NOT_IN" -> buildSetExpr(field, filter.getValue(), true);
            case "REGEX", "~=" -> field + ":~\"" + escapeValue(String.valueOf(filter.getValue())) + "\"";
            case "CONTAINS", "LIKE", "EQUALS", "=" -> field + ":\"" + escapeValue(String.valueOf(filter.getValue())) + "\"";
            default -> field + ":\"" + escapeValue(String.valueOf(filter.getValue())) + "\"";
        };
    }

    private static String buildSetExpr(String field, Object raw, boolean negated) {
        List<String> values = toStringList(raw);
        if (values.isEmpty()) {
            return "";
        }
        List<String> terms = new ArrayList<>();
        for (String v : values) {
            terms.add("\"" + escapeValue(v) + "\"");
        }
        String expr = field + ":in(" + String.join(", ", terms) + ")";
        return negated ? "NOT " + expr : expr;
    }

    private static List<String> toStringList(Object raw) {
        List<String> result = new ArrayList<>();
        if (raw instanceof Collection<?> col) {
            for (Object item : col) {
                if (item != null && StringUtils.hasText(String.valueOf(item))) {
                    result.add(String.valueOf(item).trim());
                }
            }
        } else {
            for (String token : String.valueOf(raw).split(",")) {
                if (StringUtils.hasText(token)) {
                    result.add(token.trim());
                }
            }
        }
        return result;
    }

    private static String escapeValue(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
