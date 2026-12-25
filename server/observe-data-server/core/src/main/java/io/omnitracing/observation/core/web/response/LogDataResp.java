package io.omnitracing.observation.core.web.response;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class LogDataResp {

    private long idx;
    private boolean hasMore;

    private Map<String, Object> log;

    public LogDataResp() {}

    public LogDataResp(long idx, boolean hasMore) {
        this.idx = idx;
        this.hasMore = hasMore;
    }

    public LogDataResp(long idx, boolean hasMore, Map<String, Object> log) {
        this.idx = idx;
        this.hasMore = hasMore;
        this.log = log;
    }

}
