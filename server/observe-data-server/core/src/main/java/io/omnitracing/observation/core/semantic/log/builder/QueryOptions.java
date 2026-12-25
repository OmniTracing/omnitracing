package io.omnitracing.observation.core.semantic.log.builder;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class QueryOptions {
    private Integer concurrency;
    private Integer parallelReaders;
    private Boolean ignoreGlobalTimeFilter;
    private Boolean allowPartialResponse;
    private String timeOffset;

    public String toQuery() {
        List<String> options = new ArrayList<>();
        if (concurrency != null) options.add("concurrency=" + concurrency);
        if (parallelReaders != null) options.add("parallel_readers=" + parallelReaders);
        if (ignoreGlobalTimeFilter != null) options.add("ignore_global_time_filter=" + ignoreGlobalTimeFilter);
        if (allowPartialResponse != null) options.add("allow_partial_response=" + allowPartialResponse);
        if (timeOffset != null) options.add("time_offset=" + timeOffset);

        return options.isEmpty() ? "" : "options(" + String.join(", ", options) + ")";
    }

    public void setOption(String key, Object value) {
        // 设置选项逻辑
    }
}
