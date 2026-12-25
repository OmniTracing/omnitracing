package io.omnitracing.flink.jaeger.trace.processor.model.jaeger;

import lombok.Data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @create 2025/6/19 20:18
 * @description TODO
 */
@Data
public class TailSampledTraceIdWindowCollector {

    private Map<String, Boolean> sampledTraceId = new HashMap<>();

    public List<String> res = new ArrayList<>();

    public void addTraceId(String traceId, Boolean report){
        if (!sampledTraceId.containsKey(traceId)){
            sampledTraceId.put(traceId, report);
        }else{
            if (sampledTraceId.get(traceId) && !report){
                sampledTraceId.put(traceId, false);
            }
        }
    }
}
