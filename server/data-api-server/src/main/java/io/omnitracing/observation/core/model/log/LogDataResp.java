package io.omnitracing.observation.core.model.log;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 结构化日志响应对象（与 observe-data-server LogDataResp 对齐）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogDataResp {

    private long idx;
    private boolean hasMore;
    private Map<String, Object> log;

    public String getMessage() {
        if (log == null) return null;
        Object msg = log.get("_msg");
        return msg != null ? String.valueOf(msg) : null;
    }

    public String getSeverity() {
        if (log == null) return null;
        Object sev = log.get("severity");
        return sev != null ? String.valueOf(sev) : null;
    }

    public String getTraceId() {
        if (log == null) return null;
        Object tid = log.get("trace_id");
        return tid != null ? String.valueOf(tid) : null;
    }

    public String getSpanId() {
        if (log == null) return null;
        Object sid = log.get("span_id");
        return sid != null ? String.valueOf(sid) : null;
    }

    public String getInstanceId() {
        if (log == null) return null;
        Object iid = log.get("service.instance.id");
        return iid != null ? String.valueOf(iid) : null;
    }

    public String getServiceName() {
        if (log == null) return null;
        Object sn = log.get("service.name");
        return sn != null ? String.valueOf(sn) : null;
    }

    public String getNamespace() {
        if (log == null) return null;
        Object ns = log.get("service.namespace");
        return ns != null ? String.valueOf(ns) : null;
    }

    public String getTimeString() {
        if (log == null) return null;
        Object t = log.get("_time");
        return t != null ? String.valueOf(t) : null;
    }
}
