package io.omnitracing.observation.observequeryservice.tool.dto.trace;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 链路追踪诊断摘要（面向 Agent 的紧凑结构）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TraceSummary {

    private String traceId;
    private double totalDurationMs;
    private int spanCount;
    private int serviceCount;
    private List<String> services;

    /**
     * N+1 循环调用聚合告警
     */
    private List<LoopingCallPattern> loopingPatterns;

    /**
     * 慢 Span 列表
     */
    private List<SlowSpanInfo> slowSpans;

    /**
     * 错误/异常 Span 列表
     */
    private List<ErrorSpanInfo> errorSpans;

    /**
     * 自然语言诊断概览
     */
    private String summaryText;
}
