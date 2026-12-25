package io.omnitracing.observation.core.semantic.log.builder;

import java.util.ArrayList;
import java.util.List;

public class LogQLBuilder {

    // level = info  and message : "rpc_server_handled_seconds_bucket"

    private long startTime;
    private long endTime;

    private List<String> searchTerms = new ArrayList<>();
    private List<FieldFilter> fieldFilters = new ArrayList<>();
    private LogicalGroup logicalGroup;
    private StreamFilter streamFilter;
    private List<Pipe> pipes = new ArrayList<>();
    private QueryOptions options = new QueryOptions();

    public LogQLBuilder withTimeRange(long startTime, long endTime) {
        this.startTime = startTime;
        this.endTime = endTime;
        return this;
    }

    public LogQLBuilder withSearchTerm(String term) {
        this.searchTerms.add(term);
        return this;
    }

    public LogQLBuilder withFieldFilter(FieldFilter filter) {
        this.fieldFilters.add(filter);
        return this;
    }

    public LogQLBuilder withLogicalGroup(LogicalGroup group) {
        this.logicalGroup = group;
        return this;
    }

    public LogQLBuilder withStreamFilter(StreamFilter filter) {
        this.streamFilter = filter;
        return this;
    }

    public LogQLBuilder withPipe(Pipe pipe) {
        this.pipes.add(pipe);
        return this;
    }

    public LogQLBuilder withOption(String key, Object value) {
        options.setOption(key, value);
        return this;
    }

    public String build() {
        List<String> parts = new ArrayList<>();

//        if (!options.isEmpty()) {
//            parts.add(options.toQuery());
//        }

//        if (timeFilter != null) {
//            parts.add(timeFilter.toLogsQL());
//        }

        if (streamFilter != null && !streamFilter.getLabels().isEmpty()) {
            parts.add(streamFilter.toQueryOption());
        }

        for (String term : searchTerms) {
            parts.add(quoteIfNeeded(term));
        }

        for (FieldFilter filter : fieldFilters) {
            parts.add(filter.toQueryOption());
        }

        if (logicalGroup != null) {
            String logicalExpr = logicalGroup.toLogsQL();
            if (!logicalExpr.isEmpty()) {
                parts.add(logicalExpr);
            }
        }

        for (Pipe pipe : pipes) {
            String pipeExpr = pipe.toQueryOption();
            if (!pipeExpr.isEmpty()) {
                parts.add(pipeExpr);
            }
        }

        return String.join(" ", parts);
    }

    private String quoteIfNeeded(String value) {
        if (value.matches(".*[\\s\\(\\)\\{\\}\\[\\]\\:\\=\\!\\~\\<\\>\\,\\\"\\'\\`].*")) {
            return "\"" + value.replace("\"", "\\\"") + "\"";
        }
        return value;
    }
}
