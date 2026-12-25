package io.omnitracing.observation.core.storage.trace.localbloom;

import lombok.Data;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * @create 2025/12/30 11:36
 * @description TODO
 */
@Data
public class AggsTraceIdByTimeCollector {
    private Map<String, Set<String>> minuteTimeMapTraceIds = new HashMap<>();
}
