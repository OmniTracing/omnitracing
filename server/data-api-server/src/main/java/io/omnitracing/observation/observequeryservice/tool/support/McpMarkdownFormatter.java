package io.omnitracing.observation.observequeryservice.tool.support;

import tools.jackson.databind.ObjectMapper;
import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.core.model.trace.TraceBriefInfo;
import io.omnitracing.observation.core.model.trace.TraceQueryResult;
import io.omnitracing.observation.observequeryservice.model.event.EventListResult;
import io.omnitracing.observation.observequeryservice.tool.dto.aggregate.IncidentDiagnosisReport;
import io.omnitracing.observation.observequeryservice.tool.dto.aggregate.ServiceOverviewResult;
import io.omnitracing.observation.observequeryservice.tool.dto.log.LogQueryResult;
import io.omnitracing.observation.observequeryservice.model.metric.Metric;
import io.omnitracing.observation.observequeryservice.model.metric.MetricGroup;
import io.omnitracing.observation.observequeryservice.model.metric.MetricGroupCategory;
import io.omnitracing.observation.observequeryservice.model.metric.MetricLabel;
import io.omnitracing.observation.observequeryservice.tool.dto.metric.CategorizedMetricsResult;
import io.omnitracing.observation.observequeryservice.tool.dto.metric.MetricSeriesSummary;
import io.omnitracing.observation.observequeryservice.tool.dto.topology.TopologyResult;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.ErrorSpanInfo;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.LoopingCallPattern;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.SlowSpanInfo;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.TraceSummary;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 面向 AIOps 智能体的标准 Markdown 格式化器
 * 将可观测信号（链路、日志、指标、拓扑、变更事件及复合诊断）转换为结构化、高密度、易读的 Markdown 文本
 */
public final class McpMarkdownFormatter {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final Set<String> INTERNAL_NOISE_FIELDS = Set.of(
            "_stream", "_stream_id", "trace.sampled"
    );

    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private McpMarkdownFormatter() {}

    // ==========================================
    // 1. 基础状态卡片与构建组件
    // ==========================================

    /**
     * 渲染查询请求被安全护栏拦截卡片
     */
    public static String renderRejected(String reason, String suggestion) {
        StringBuilder sb = new StringBuilder();
        sb.append("### 🚫 [REJECTED] 查询请求被安全护栏拦截\n\n");
        sb.append("> **拦截原因**: ").append(reason != null ? reason : "参数不符合安全规范").append("\n\n");
        if (suggestion != null && !suggestion.trim().isEmpty()) {
            sb.append("> 💡 **修正建议**: ").append(suggestion.trim()).append("\n");
        }
        return sb.toString();
    }

    /**
     * 渲染查询结果为空卡片
     */
    public static String renderEmpty(String summary, String suggestion) {
        StringBuilder sb = new StringBuilder();
        sb.append("### ℹ️ [EMPTY] 未检索到数据\n\n");
        sb.append("> **结果说明**: ").append(summary != null ? summary : "未查询到匹配的观测数据").append("\n\n");
        if (suggestion != null && !suggestion.trim().isEmpty()) {
            sb.append("> 💡 **调整建议**: ").append(suggestion.trim()).append("\n");
        }
        return sb.toString();
    }

    /**
     * 渲染执行异常卡片
     */
    public static String renderError(String message, String suggestion) {
        StringBuilder sb = new StringBuilder();
        sb.append("### ❌ [ERROR] 服务执行异常\n\n");
        sb.append("> **异常详情**: ").append(message != null ? message : "未知异常").append("\n\n");
        if (suggestion != null && !suggestion.trim().isEmpty()) {
            sb.append("> 💡 **排查指引**: ").append(suggestion.trim()).append("\n");
        }
        return sb.toString();
    }

    /**
     * 通用 GitHub Flavored Markdown 表格构建器
     */
    public static String renderTable(List<String> headers, List<List<String>> rows) {
        if (headers == null || headers.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();

        // 1. Header 行
        sb.append("| ");
        for (String h : headers) {
            sb.append(sanitizeCell(h)).append(" | ");
        }
        sb.append("\n");

        // 2. 分隔线
        sb.append("| ");
        for (int i = 0; i < headers.size(); i++) {
            sb.append(":--- | ");
        }
        sb.append("\n");

        // 3. 数据行
        if (rows != null) {
            for (List<String> row : rows) {
                sb.append("| ");
                for (int i = 0; i < headers.size(); i++) {
                    String val = (row != null && i < row.size()) ? row.get(i) : "-";
                    sb.append(sanitizeCell(val)).append(" | ");
                }
                sb.append("\n");
            }
        }
        sb.append("\n");
        return sb.toString();
    }

    // ==========================================
    // 2. 链路追踪（Trace）信号渲染
    // ==========================================

    /**
     * 渲染链路详情诊断摘要 (TraceSummary)
     */
    public static String renderTraceSummary(TraceSummary summary) {
        if (summary == null) {
            return renderEmpty("链路数据为空", "请核对 traceId 是否存在");
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("### ✅ [SUCCESS] 链路分析报告 (`%s`)\n\n", summary.getTraceId()));

        // 基础概览
        sb.append("- **链路总耗时**: `").append(String.format("%.2f ms", summary.getTotalDurationMs())).append("`\n");
        sb.append("- **Span 总数**: `").append(summary.getSpanCount()).append("`\n");
        sb.append("- **涉及微服务 (").append(summary.getServiceCount()).append(")**: ");
        if (summary.getServices() != null && !summary.getServices().isEmpty()) {
            sb.append(String.join(", ", summary.getServices().stream().map(s -> "`" + s + "`").toList()));
        } else {
            sb.append("未知");
        }
        sb.append("\n\n");

        // 1. N+1 / 微循环重复调用告警 (最高排障优先级)
        if (summary.getLoopingPatterns() != null && !summary.getLoopingPatterns().isEmpty()) {
            sb.append("#### ⚠️ 微循环 / N+1 瓶颈预警\n");
            List<String> headers = List.of("涉及服务", "调用操作", "频次", "累计耗时", "耗时占比", "诊断结论");
            List<List<String>> rows = new ArrayList<>();
            for (LoopingCallPattern p : summary.getLoopingPatterns()) {
                rows.add(List.of(
                        "`" + p.getServiceName() + "`",
                        "`" + p.getOperationName() + "`",
                        p.getCount() + " 次",
                        String.format("%.2f ms", p.getTotalDurationMs()),
                        String.format("%.1f%%", p.getPercentageOfTotal()),
                        p.getWarning() != null ? p.getWarning() : "疑似密集循环调用"
                ));
            }
            sb.append(renderTable(headers, rows));
        }

        // 2. Top 慢 Span
        if (summary.getSlowSpans() != null && !summary.getSlowSpans().isEmpty()) {
            sb.append("#### ⏱️ Top 慢调用 (Self-Time)\n");
            List<String> headers = List.of("Span ID", "微服务", "操作", "自身耗时", "总耗时");
            List<List<String>> rows = new ArrayList<>();
            for (SlowSpanInfo s : summary.getSlowSpans()) {
                rows.add(List.of(
                        "`" + s.getSpanId() + "`",
                        "`" + s.getServiceName() + "`",
                        s.getOperationName(),
                        String.format("%.2f ms", s.getSelfTimeMs()),
                        String.format("%.2f ms", s.getDurationMs())
                ));
            }
            sb.append(renderTable(headers, rows));
        }

        // 3. 错误 Span
        if (summary.getErrorSpans() != null && !summary.getErrorSpans().isEmpty()) {
            sb.append("#### ❌ 异常与错误 Span\n");
            List<String> headers = List.of("Span ID", "微服务", "操作", "错误类型", "异常详情");
            List<List<String>> rows = new ArrayList<>();
            for (ErrorSpanInfo err : summary.getErrorSpans()) {
                rows.add(List.of(
                        "`" + err.getSpanId() + "`",
                        "`" + err.getServiceName() + "`",
                        err.getOperationName(),
                        "`" + (err.getErrorType() != null ? err.getErrorType() : "ERROR") + "`",
                        err.getErrorMessage() != null ? err.getErrorMessage() : "-"
                ));
            }
            sb.append(renderTable(headers, rows));
        }

        // 4. 自然语言提炼
        if (summary.getSummaryText() != null && !summary.getSummaryText().isEmpty()) {
            sb.append("> **诊断概览**: ").append(summary.getSummaryText()).append("\n");
        }

        return sb.toString();
    }

    /**
     * 渲染链路列表 (Trace List)
     * 支持 TraceQueryResult (底层 observe-data-server 结构)、Map、List 等多种格式
     */
    public static String renderTraceList(String serviceName, String namespace, Object traceListData, int limit) {
        if (traceListData == null) {
            return renderEmpty(
                    String.format("服务 '%s' (namespace='%s') 未查询到匹配的链路数据", serviceName, namespace),
                    "可尝试调整时间窗口、放宽标签过滤或将 onlyErrors 设为 false 查询全部链路"
            );
        }

        List<List<String>> rows = new ArrayList<>();
        List<String> headers = List.of("序号", "Trace ID", "状态", "总耗时", "发生时间", "入口 API / 关键操作");
        String nextCursor = null;

        if (traceListData instanceof TraceQueryResult queryResult) {
            nextCursor = queryResult.getNextCursor();
            if (queryResult.getTraces() != null) {
                int idx = 1;
                for (Map.Entry<String, TraceBriefInfo> entry : queryResult.getTraces().entrySet()) {
                    if (idx > limit) break;
                    String tid = entry.getKey();
                    TraceBriefInfo info = entry.getValue();
                    if (info == null) {
                        rows.add(List.of(String.valueOf(idx++), "`" + tid + "`", "-", "-", "-", "-"));
                        continue;
                    }
                    String actualTid = (info.getTraceId() != null && !info.getTraceId().isEmpty()) ? info.getTraceId() : tid;
                    String status = info.isSuccess() ? "🟢 正常" : "🔴 异常";
                    String duration = formatMicroDuration(info.getDuration());
                    String time = formatEpochMillis(info.getStartTime());
                    String api = (info.getApi() != null && !info.getApi().isEmpty()) ? "`" + info.getApi() + "`" : "-";
                    rows.add(List.of(String.valueOf(idx++), "`" + actualTid + "`", status, duration, time, api));
                }
            }
        } else if (traceListData instanceof Map<?, ?> map) {
            Object nextCurObj = map.get("next_cursor");
            if (nextCurObj != null) {
                nextCursor = String.valueOf(nextCurObj);
            }
            Object tracesObj = map.get("traces");
            if (tracesObj instanceof Map<?, ?> traceMap) {
                int idx = 1;
                for (Map.Entry<?, ?> entry : traceMap.entrySet()) {
                    if (idx > limit) break;
                    String tid = String.valueOf(entry.getKey());
                    Object val = entry.getValue();
                    if (val instanceof TraceBriefInfo info) {
                        String actualTid = (info.getTraceId() != null && !info.getTraceId().isEmpty()) ? info.getTraceId() : tid;
                        String status = info.isSuccess() ? "🟢 正常" : "🔴 异常";
                        String duration = formatMicroDuration(info.getDuration());
                        String time = formatEpochMillis(info.getStartTime());
                        String api = (info.getApi() != null && !info.getApi().isEmpty()) ? "`" + info.getApi() + "`" : "-";
                        rows.add(List.of(String.valueOf(idx++), "`" + actualTid + "`", status, duration, time, api));
                    } else if (val instanceof Map<?, ?> infoMap) {
                        String actualTid = getMapValue(infoMap, tid, "traceId", "trace_id");
                        boolean success = Boolean.TRUE.equals(infoMap.get("success"));
                        long duration = extractLongFromMap(infoMap, "duration", "cost");
                        long startTime = extractLongFromMap(infoMap, "startTime", "start_time", "time");
                        String api = getMapValue(infoMap, "-", "api", "operationName", "name");
                        String status = success ? "🟢 正常" : "🔴 异常";
                        rows.add(List.of(String.valueOf(idx++), "`" + actualTid + "`", status, formatMicroDuration(duration), formatEpochMillis(startTime), "`" + api + "`"));
                    } else {
                        rows.add(List.of(String.valueOf(idx++), "`" + tid + "`", "-", "-", "-", "-"));
                    }
                }
            } else {
                int idx = 1;
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    if (idx > limit) break;
                    String key = String.valueOf(entry.getKey());
                    if ("next_cursor".equals(key) || "cursor".equals(key)) continue;
                    rows.add(List.of(String.valueOf(idx++), "`" + key + "`", "-", "-", "-", String.valueOf(entry.getValue())));
                }
            }
        } else if (traceListData instanceof List<?> list) {
            int idx = 1;
            for (Object item : list) {
                if (idx > limit) break;
                if (item instanceof TraceBriefInfo info) {
                    String status = info.isSuccess() ? "🟢 正常" : "🔴 异常";
                    rows.add(List.of(String.valueOf(idx++), "`" + info.getTraceId() + "`", status, formatMicroDuration(info.getDuration()), formatEpochMillis(info.getStartTime()), "`" + info.getApi() + "`"));
                } else if (item instanceof Map<?, ?> map) {
                    String tid = getMapValue(map, "未知", "traceId", "trace_id");
                    String duration = getMapValue(map, "-", "duration", "cost");
                    String op = getMapValue(map, "-", "operationName", "name", "summary", "api");
                    String status = map.containsKey("success") ? (Boolean.TRUE.equals(map.get("success")) ? "🟢 正常" : "🔴 异常") : "-";
                    rows.add(List.of(String.valueOf(idx++), "`" + tid + "`", status, duration, "-", op));
                } else if (item != null) {
                    rows.add(List.of(String.valueOf(idx++), "`" + item.toString() + "`", "-", "-", "-", "-"));
                }
            }
        }

        if (rows.isEmpty()) {
            return renderEmpty(
                    String.format("服务 '%s' (namespace='%s') 未查询到匹配的链路数据", serviceName, namespace),
                    "可尝试调整时间窗口、放宽标签过滤或将 onlyErrors 设为 false 查询全部链路"
            );
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("### ✅ [SUCCESS] 成功检索到服务 '%s' (namespace='%s') 的链路列表\n\n", serviceName, namespace));
        sb.append(String.format("- **匹配链路数**: `%d 条` (已限制展示前 %d 条)\n", rows.size(), limit));
        if (nextCursor != null && !nextCursor.trim().isEmpty()) {
            sb.append(String.format("- **分页游标**: `%s` (如需查询下一页，可携带 cursor 参数)\n", nextCursor.trim()));
        }
        sb.append("\n");

        sb.append(renderTable(headers, rows));
        sb.append(String.format("> 💡 **下一步指引**: 可复制上述感兴趣的 `traceId`，调用 `get_trace_detail_summary` 工具进行微循环瓶颈与慢 Span 深度剖析。\n"));
        return sb.toString();
    }

    // ==========================================
    // 3. 日志（Log）信号渲染
    // ==========================================

    /**
     * 渲染受控日志检索结果 (LogQueryResult)
     */
    public static String renderLogQueryResult(LogQueryResult result) {
        if (result == null || result.getLogs() == null || result.getLogs().isEmpty()) {
            return renderEmpty("未检索到匹配的日志行", "可尝试放宽关键词或时间窗口后重试");
        }

        StringBuilder sb = new StringBuilder();
        String targetTitle = (result.getServiceName() != null && !result.getServiceName().trim().isEmpty())
                ? String.format("服务 '%s' (namespace='%s')", result.getServiceName(), result.getNamespace())
                : String.format("全链路日志 (namespace='%s')", result.getNamespace());
        sb.append(String.format("### ✅ [SUCCESS] %s 日志检索完成\n\n", targetTitle));

        sb.append(String.format("- **返回条数**: `%d 条`\n", result.getTotalReturned()));
        if (result.getQuerySummary() != null && !result.getQuerySummary().isEmpty()) {
            sb.append("- **检索条件说明**: ").append(result.getQuerySummary()).append("\n");
        }
        sb.append("\n");

        List<Map<String, Object>> logList = new ArrayList<>();
        boolean hasTraceId = false;

        for (LogDataResp resp : result.getLogs()) {
            if (resp == null) {
                continue;
            }
            if (resp.getTraceId() != null && !resp.getTraceId().trim().isEmpty()) {
                hasTraceId = true;
            }

            Map<String, Object> rawLog = resp.getLog();
            Map<String, Object> cleanLog = new LinkedHashMap<>();
            if (rawLog != null && !rawLog.isEmpty()) {
                for (Map.Entry<String, Object> entry : rawLog.entrySet()) {
                    if (entry.getKey() != null && !INTERNAL_NOISE_FIELDS.contains(entry.getKey())) {
                        cleanLog.put(entry.getKey(), entry.getValue());
                    }
                }
            } else {
                if (resp.getTimeString() != null) cleanLog.put("_time", resp.getTimeString());
                if (resp.getSeverity() != null) cleanLog.put("severity", resp.getSeverity());
                if (resp.getServiceName() != null) cleanLog.put("service.name", resp.getServiceName());
                if (resp.getInstanceId() != null) cleanLog.put("service.instance.id", resp.getInstanceId());
                if (resp.getTraceId() != null) cleanLog.put("trace_id", resp.getTraceId());
                if (resp.getSpanId() != null) cleanLog.put("span_id", resp.getSpanId());
                if (resp.getMessage() != null) cleanLog.put("_msg", resp.getMessage());
            }
            logList.add(cleanLog);
        }

        sb.append("```json\n");
        try {
            sb.append(OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(logList));
        } catch (Exception e) {
            sb.append("[]");
        }
        sb.append("\n```\n");

        if (hasTraceId) {
            sb.append("\n> 💡 **下钻提示**: 日志若含有 `traceId`，可复制上述感兴趣的 `traceId` 调用 `get_trace_detail_summary` 工具进行完整分布式调用链路与微循环深度诊断");
        }
        return sb.toString();
    }

    // ==========================================
    // 4. 指标（Metric）信号渲染
    // ==========================================

    /**
     * 渲染指标时序分析提炼结果 (MetricSeriesSummary)
     */
    public static String renderMetricSeriesSummary(MetricSeriesSummary summary) {
        if (summary == null) {
            return renderEmpty("指标时序数据为空", "请检查指标名是否已建模或该时间段是否有数据打点");
        }

        StringBuilder sb = new StringBuilder();
        String unit = summary.getUnit() != null ? summary.getUnit() : "";
        sb.append(String.format("### ✅ [SUCCESS] 指标时序分析: `%s` (%s)\n\n",
                summary.getMetricAlias() != null ? summary.getMetricAlias() : summary.getMetricName(),
                summary.getServiceName()));

        // 趋势判定
        String trendBadge = switch (summary.getTrend() != null ? summary.getTrend() : "STABLE") {
            case "SPIKE" -> "🔴 `SPIKE` (突刺/剧增)";
            case "INCREASING" -> "🟡 `INCREASING` (持续攀升)";
            case "DECREASING" -> "🔵 `DECREASING` (持续下降)";
            default -> "🟢 `STABLE` (平稳运行)";
        };

        sb.append("- **服务/命名空间**: `").append(summary.getServiceName()).append("` / `").append(summary.getNamespace()).append("`\n");
        sb.append("- **指标趋势判定**: ").append(trendBadge).append("\n");
        sb.append("- **核心统计值**: ");
        sb.append(String.format("当前值=`%.2f%s` | 均值=`%.2f%s` | 峰值=`%.2f%s` | 谷值=`%.2f%s`\n\n",
                summary.getCurrent(), unit, summary.getAvg(), unit, summary.getMax(), unit, summary.getMin(), unit));

        // 采样点表格 (Token 预算控制)
        if (summary.getSampledPoints() != null && !summary.getSampledPoints().isEmpty()) {
            sb.append("#### 📉 降采样时序关键点\n");
            List<String> headers = List.of("采样时间", "指标数值 (" + unit + ")");
            List<List<String>> rows = new ArrayList<>();
            for (MetricSeriesSummary.SampledPoint pt : summary.getSampledPoints()) {
                rows.add(List.of(pt.getTime(), String.format("%.2f", pt.getValue())));
            }
            sb.append(renderTable(headers, rows));
        }

        return sb.toString();
    }

    /**
     * 渲染分类指标元数据定义（系统指标 + 应用自定义指标）
     */
    public static String renderCategorizedMetrics(CategorizedMetricsResult result) {
        if (result == null) {
            return renderEmpty("指标元数据定义为空", "语义元数据层暂无可用指标");
        }

        StringBuilder sb = new StringBuilder();
        String serviceName = result.getServiceName();
        boolean hasService = serviceName != null && !serviceName.trim().isEmpty();

        if (hasService) {
            sb.append(String.format("### 📊 系统与服务可用指标语义库 (系统指标 %d 项, 服务 '%s' 自定义指标 %d 项)\n\n",
                    result.getTotalSystemMetrics(), serviceName, result.getTotalCustomMetrics()));
        } else {
            sb.append(String.format("### 📊 系统可用指标语义库 (共 %d 项系统指标已建模)\n\n",
                    result.getTotalSystemMetrics()));
        }

        sb.append("调用 `query_metric_series` 时，请携带表格中的【指标组 Key (`metric_group_key`)】与【指标 Key / 语义别名 (`metric_name`)】以保证指标唯一定位与时序检索：\n\n");

        Map<MetricGroupCategory, List<MetricGroup>> catGroups = result.getCategorizedGroups();
        List<String> headers = List.of("指标组 Key", "指标组名称", "指标 Key", "语义别名", "单位", "可用过滤维度 (Labels)", "描述");

        if (catGroups != null) {
            for (MetricGroupCategory cat : MetricGroupCategory.values()) {
                List<MetricGroup> groups = catGroups.get(cat);
                if (groups == null || groups.isEmpty()) {
                    continue;
                }

                // 收集该分类下所有的指标行
                List<List<String>> rows = new ArrayList<>();
                for (MetricGroup group : groups) {
                    if (group.getMetrics() == null || group.getMetrics().isEmpty()) {
                        continue;
                    }
                    String groupKey = (group.getMetricGroupKey() != null && !group.getMetricGroupKey().isEmpty())
                            ? "`" + group.getMetricGroupKey() + "`"
                            : "-";
                    String groupAlias = (group.getMetricGroupAlias() != null && !group.getMetricGroupAlias().isEmpty())
                            ? group.getMetricGroupAlias()
                            : "-";

                    String labelsStr = "-";
                    if (group.getLabels() != null && !group.getLabels().isEmpty()) {
                        List<String> labelKeys = group.getLabels().stream()
                                .map(MetricLabel::getLabelKey)
                                .filter(Objects::nonNull)
                                .filter(k -> !k.isEmpty())
                                .map(k -> "`" + k + "`")
                                .toList();
                        if (!labelKeys.isEmpty()) {
                            labelsStr = String.join(", ", labelKeys);
                        }
                    }

                    String groupDesc = "-";
                    if (group.getMetricGroupKeyDesc() != null && !group.getMetricGroupKeyDesc().trim().isEmpty()) {
                        groupDesc = group.getMetricGroupKeyDesc().trim();
                    } else if (group.getMetricRegistryDesc() != null && !group.getMetricRegistryDesc().trim().isEmpty()) {
                        groupDesc = group.getMetricRegistryDesc().trim();
                    }

                    for (Metric m : group.getMetrics()) {
                        String metricKey = m.getMetricKey() != null ? "`" + m.getMetricKey() + "`" : "-";
                        String alias = m.getMetricAlias() != null && !m.getMetricAlias().isEmpty() ? "`" + m.getMetricAlias() + "`" : "-";
                        String unit = m.getUnit() != null && !m.getUnit().isEmpty() ? m.getUnit() : "-";

                        rows.add(List.of(
                                groupKey,
                                groupAlias,
                                metricKey,
                                alias,
                                unit,
                                labelsStr,
                                groupDesc
                        ));
                    }
                }

                // 仅当该分类下有实际指标时才渲染表格
                if (!rows.isEmpty()) {
                    sb.append(String.format("#### %s %s (%s, 共 %d 项)\n\n",
                            cat.getIcon(), cat.getDisplayName(), cat.getCode(), rows.size()));
                    sb.append(renderTable(headers, rows));
                }
            }
        }

        // 底部提示信息
        if (!hasService) {
            sb.append("> 💡 **提示**: 传入 `service_name` 参数可组合查询该微服务特有的业务自定义指标组；调用 `query_metric_series` 时请传入【指标组 Key】与【指标 Key】以确保唯一定位。\n");
        } else if (result.getTotalCustomMetrics() == 0) {
            sb.append(String.format("> 💡 **提示**: 微服务 `%s` 暂未登记业务自定义指标。\n", serviceName));
        } else {
            sb.append(String.format("> 💡 **提示**: 查询微服务 `%s` 自定义指标时序时，请在 `query_metric_series` 中传入对应的 `serviceName`、`metric_group_key` 与 `metric_name`。\n", serviceName));
        }

        return sb.toString();
    }

    // ==========================================
    // 5. 拓扑（Topology）信号渲染
    // ==========================================

    /**
     * 渲染拓扑依赖关系 (TopologyResult)
     */
    public static String renderTopologyResult(TopologyResult topology) {
        if (topology == null) {
            return renderEmpty("拓扑信息为空", "请检查服务名与命名空间是否正确");
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("### 🔗 服务依赖拓扑关系: `%s` (环境: `%s`)\n\n",
                topology.getServiceName(), topology.getNamespace()));

        int upCount = topology.getUpstreamNodes() != null ? topology.getUpstreamNodes().size() : 0;
        int downCount = topology.getDownstreamNodes() != null ? topology.getDownstreamNodes().size() : 0;

        sb.append(String.format("- **⬆️ 上游调用方 (共 %d 个)**: 流量直接来源，故障时评估影响面\n", upCount));
        if (upCount > 0) {
            for (Object up : topology.getUpstreamNodes()) {
                sb.append("  - `").append(up).append("`\n");
            }
        } else {
            sb.append("  - *(无外部上游调用方记录)*\n");
        }
        sb.append("\n");

        sb.append(String.format("- **⬇️ 下游被依赖方 (共 %d 个)**: 下游依赖组件，排查级联雪崩或慢依赖\n", downCount));
        if (downCount > 0) {
            for (Object down : topology.getDownstreamNodes()) {
                sb.append("  - `").append(down).append("`\n");
            }
        } else {
            sb.append("  - *(无下游服务依赖记录)*\n");
        }
        sb.append("\n");

        return sb.toString();
    }

    // ==========================================
    // 6. 变更事件（Event）信号渲染
    // ==========================================

    /**
     * 渲染运维变更事件列表 (EventListResult)
     */
    public static String renderEventListResult(String serviceName, String env, EventListResult result) {
        if (result == null || result.getList() == null || result.getList().isEmpty()) {
            return renderEmpty(
                    String.format("服务 '%s' (env='%s') 在指定时间窗口内未发生任何部署或配置变更事件", serviceName, env),
                    "可尝试将时间窗口向前扩大（如使用 duration='6h' 或 '24h'）重新排查"
            );
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("### 🚀 运维变更事件列表: `%s` (环境: `%s`)\n\n", serviceName, env));
        sb.append(String.format("- **变更总数**: `%d 项` (当前展示最近 %d 条)\n\n", result.getTotal(), result.getList().size()));

        List<String> headers = List.of("发生时间", "变更来源", "事件类型", "变更标题 / 详情", "状态 / 操作人");
        List<List<String>> rows = new ArrayList<>();
        for (Object item : result.getList()) {
            if (item instanceof Map<?, ?> map) {
                String timeStr = formatMapTimestamp(map);
                String source = getMapValue(map, "-", "source");
                String type = getMapValue(map, "-", "type");
                String title = getMapValue(map, "-", "title", "content");
                String status = getMapValue(map, "OK", "status");
                String op = map.get("operator") != null ? " (" + map.get("operator") + ")" : "";
                rows.add(List.of(timeStr, "`" + source + "`", "`" + type + "`", title, status + op));
            } else if (item != null) {
                rows.add(List.of("-", "-", "-", item.toString(), "-"));
            }
        }

        sb.append(renderTable(headers, rows));
        sb.append("> 💡 **归因建议**: 80% 的线上故障通常由变更引入，建议优先比对上述发布上线或配置调整的时间戳是否与告警时间重合。\n");
        return sb.toString();
    }

    // ==========================================
    // 7. 故障单（Incident）信号渲染
    // ==========================================

    /**
     * 渲染故障与告警单详情
     */
    public static String renderIncidentDetail(String incidentId, Object incidentInfo) {
        if (incidentInfo == null) {
            return renderEmpty("未查询到单号 [" + incidentId + "] 的故障信息", "请核对故障单号是否有效");
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("### 🚨 故障单详情: `%s`\n\n", incidentId));

        if (incidentInfo instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                sb.append("- **").append(entry.getKey()).append("**: ").append(entry.getValue()).append("\n");
            }
        } else {
            sb.append("- **详细信息**: ").append(incidentInfo.toString()).append("\n");
        }
        sb.append("\n");
        sb.append("> 💡 **行动指引**: 可直接调用 `investigate_incident` 复合工具，一键拉取故障发生前后的变更、异常日志与下游健康度。\n");
        return sb.toString();
    }

    // ==========================================
    // 8. L2 场景聚合工具渲染
    // ==========================================

    /**
     * 渲染服务全景体检报告 (ServiceOverviewResult)
     */
    public static String renderServiceOverview(ServiceOverviewResult overview) {
        if (overview == null) {
            return renderEmpty("全景巡检数据为空", "请检查服务名与命名空间");
        }

        StringBuilder sb = new StringBuilder();
        String healthStatus = overview.getHealthStatus() != null ? overview.getHealthStatus() : "HEALTHY";
        String statusBadge = switch (healthStatus) {
            case "CRITICAL" -> "🔴 `CRITICAL` (严重受损 / 需立即处置)";
            case "WARNING" -> "🟡 `WARNING` (存在隐患 / 关注指标与日志)";
            default -> "🟢 `HEALTHY` (运行平稳)";
        };

        sb.append(String.format("# 🏥 服务全景综合体检报告: `%s` (环境: `%s`)\n\n",
                overview.getServiceName(), overview.getNamespace()));
        sb.append("> **健康度定界评级**: ").append(statusBadge).append("\n\n");

        if (overview.getHealthSummary() != null && !overview.getHealthSummary().isEmpty()) {
            sb.append(overview.getHealthSummary()).append("\n");
        }

        // 1. 黄金指标矩阵表
        if (overview.getGoldenMetrics() != null && !overview.getGoldenMetrics().isEmpty()) {
            sb.append("### 1. 📊 黄金指标表现矩阵\n");
            List<String> headers = List.of("指标", "当前值", "均值", "峰值", "趋势", "状态");
            List<List<String>> rows = new ArrayList<>();
            for (Map.Entry<String, MetricSeriesSummary> e : overview.getGoldenMetrics().entrySet()) {
                MetricSeriesSummary ms = e.getValue();
                String unit = ms.getUnit() != null ? ms.getUnit() : "";
                String indicator = "🟢 正常";
                if ("error_rate".equals(e.getKey()) && ms.getMax() > 5.0) {
                    indicator = "🔴 严重 (> 5%)";
                } else if ("cpu".equals(e.getKey()) && ms.getMax() > 80.0) {
                    indicator = "🟡 高负荷 (> 80%)";
                }
                rows.add(List.of(
                        "`" + e.getKey() + "`",
                        String.format("%.2f%s", ms.getCurrent(), unit),
                        String.format("%.2f%s", ms.getAvg(), unit),
                        String.format("%.2f%s", ms.getMax(), unit),
                        "`" + ms.getTrend() + "`",
                        indicator
                ));
            }
            sb.append(renderTable(headers, rows));
        }

        // 2. 最新异常日志
        sb.append("### 2. 📝 最新高危异常日志 (Top 5)\n");
        if (overview.getRecentErrorLogs() != null && !overview.getRecentErrorLogs().isEmpty()) {
            int idx = 1;
            for (LogDataResp logEntry : overview.getRecentErrorLogs()) {
                String time = logEntry.getTimeString() != null ? logEntry.getTimeString() : "-";
                String sev = logEntry.getSeverity() != null ? logEntry.getSeverity().toUpperCase() : "ERROR";
                String tid = logEntry.getTraceId();
                String tidBadge = (tid != null && !tid.isEmpty()) ? String.format(" `trace_id=%s`", tid) : "";
                String msg = logEntry.getMessage() != null ? logEntry.getMessage() : "";

                sb.append(String.format("- **#%d** `[%s]` 🔴 `%s`%s\n", idx++, time, sev, tidBadge));
                sb.append("```\n").append(msg).append("\n```\n");
            }
            sb.append("\n");
        } else {
            sb.append("- *(最近窗口内未捕获到 ERROR 级别日志)*\n\n");
        }

        // 3. 近期变更事件
        sb.append("### 3. 🚀 近期部署与配置变更\n");
        if (overview.getRecentChangeEvents() != null && !overview.getRecentChangeEvents().isEmpty()) {
            for (Object ev : overview.getRecentChangeEvents()) {
                if (ev instanceof Map<?, ?> map) {
                    String src = getMapValue(map, "-", "source");
                    String title = getMapValue(map, "-", "title", "content");
                    String status = getMapValue(map, "-", "status");
                    String op = map.containsKey("operator") ? " (操作人: " + map.get("operator") + ")" : "";
                    sb.append(String.format("- `[%s]` **%s**: %s%s\n", src, title, status, op));
                } else if (ev != null) {
                    sb.append("- ").append(ev.toString()).append("\n");
                }
            }
            sb.append("\n");
        } else {
            sb.append("- *(暂无近期发布上线或配置变更记录)*\n\n");
        }

        if (overview.getTopology() != null) {
            sb.append("### 4. 🔗 关键依赖拓扑\n");
            List<?> upNodes = overview.getTopology().getUpstreamNodes(), downNodes = overview.getTopology().getDownstreamNodes();
            sb.append(String.format("- 上游调用方: `%d 个`%s | 下游依赖方: `%d 个`%s\n\n",
                    upNodes == null ? 0 : upNodes.size(), formatNodeList(upNodes), downNodes == null ? 0 : downNodes.size(), formatNodeList(downNodes)));
        }

        return sb.toString();
    }

    /**
     * 渲染故障根因定界诊断简报 (IncidentDiagnosisReport)
     */
    public static String renderIncidentDiagnosisReport(IncidentDiagnosisReport report) {
        if (report == null) {
            return renderEmpty("故障定界报告生成为空", "请核对 incidentId");
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("# 🔍 故障根因快速定界简报 [单号: `%s`]\n\n", report.getIncidentId()));

        sb.append("- **受影响服务**: `").append(report.getServiceName()).append("` (环境: `").append(report.getNamespace()).append("`)\n");
        sb.append("- **触发告警项**: ").append(report.getAlertName() != null ? report.getAlertName() : "系统报警");
        if (report.getAlertTimestamp() != null && report.getAlertTimestamp() > 0) {
            sb.append(" (告警时间: ").append(formatEpochSeconds(report.getAlertTimestamp())).append(")");
        }
        sb.append("\n\n");

        // 核心嫌疑线索
        sb.append("### 🎯 根因嫌疑推断线索\n");
        if (report.getSuspectedRootCauses() != null && !report.getSuspectedRootCauses().isEmpty()) {
            for (String cause : report.getSuspectedRootCauses()) {
                sb.append("- ").append(cause).append("\n");
            }
        } else {
            sb.append("- *(未发现明显特征，建议深入排查)*\n");
        }
        sb.append("\n");

        // 关联变更
        if (report.getCorrelatedChanges() != null && !report.getCorrelatedChanges().isEmpty()) {
            sb.append("### 1. 故障时刻关联变更 (前后 30 分钟)\n");
            for (Object c : report.getCorrelatedChanges()) {
                sb.append("- ").append(c.toString()).append("\n");
            }
            sb.append("\n");
        }

        // 关联异常日志
        if (report.getCorrelatedErrorLogs() != null && !report.getCorrelatedErrorLogs().isEmpty()) {
            sb.append("### 2. 故障时刻聚集的 ERROR 日志\n");
            int idx = 1;
            for (LogDataResp entry : report.getCorrelatedErrorLogs()) {
                String time = entry.getTimeString() != null ? entry.getTimeString() : "-";
                String tid = entry.getTraceId();
                String tidBadge = (tid != null && !tid.isEmpty()) ? String.format(" `trace_id=%s`", tid) : "";
                String msg = entry.getMessage() != null ? entry.getMessage() : "";

                sb.append(String.format("- **#%d** `[%s]` 🔴 `ERROR`%s\n", idx++, time, tidBadge));
                sb.append("```\n").append(msg).append("\n```\n");
            }
            sb.append("\n");
        }

        if (report.getTopology() != null) {
            sb.append("### 3. 下游依赖拓扑影响面\n");
            List<?> downNodes = report.getTopology().getDownstreamNodes();
            sb.append(String.format("- 下游存在 `%d` 个被依赖组件%s，可结合下游服务的 `inspect_service_overview` 排除连锁故障。\n\n",
                    downNodes == null ? 0 : downNodes.size(), formatNodeList(downNodes)));
        }

        // 智能体后续行动指引
        sb.append("> 💡 **建议智能体后续行动步骤**:\n");
        sb.append("> 1. 若存在高嫌疑变更，建议优先执行发布回滚或联系变更责任人；\n");
        sb.append("> 2. 若存在集中异常日志或超时，调用 `query_trace_list` 提取慢/错请求调用链路，排查微循环性能瓶颈；\n");
        sb.append("> 3. 若怀疑硬件或下游饱和，调用 `query_metric_series` 对比 CPU/Latency 历史基线。\n");

        return sb.toString();
    }

    // ==========================================
    // 内部私有辅助方法
    // ==========================================

    private static String formatNodeList(List<?> nodes) {
        if (nodes == null || nodes.isEmpty()) return "";
        String joined = nodes.stream().filter(Objects::nonNull).map(n -> "`" + n + "`").collect(java.util.stream.Collectors.joining(", "));
        return joined.isEmpty() ? "" : " (" + joined + ")";
    }

    private static String sanitizeCell(String text) {
        if (text == null) return "-";
        return text.replace("\r\n", " ").replace("\n", " ").replace("\r", " ").replace("|", "\\|").trim();
    }

    private static String formatMapTimestamp(Map<?, ?> map) {
        Object val = map.get("timestamp");
        if (val == null) {
            val = map.get("time");
        }
        if (val instanceof Number num) {
            long sec = num.longValue();
            if (sec > 1_000_000_000_000_000L) { // nano
                sec = sec / 1_000_000_000L;
            } else if (sec > 1_000_000_000_000L) { // milli
                sec = sec / 1000L;
            }
            return formatEpochSeconds(sec);
        }
        return val != null ? String.valueOf(val) : "-";
    }

    private static String getMapValue(Map<?, ?> map, String defaultValue, String... keys) {
        if (map == null) {
            return defaultValue;
        }
        for (String key : keys) {
            Object val = map.get(key);
            if (val != null) {
                return String.valueOf(val);
            }
        }
        return defaultValue;
    }

    private static String formatEpochSeconds(Long epochSeconds) {
        if (epochSeconds == null || epochSeconds <= 0) {
            return "-";
        }
        try {
            return TIME_FORMATTER.format(Instant.ofEpochSecond(epochSeconds));
        } catch (Exception e) {
            return String.valueOf(epochSeconds);
        }
    }

    private static String formatMicroDuration(long micros) {
        if (micros <= 0) {
            return "-";
        }
        if (micros >= 1_000_000) {
            return String.format(Locale.ROOT, "%.2fs", micros / 1_000_000.0);
        }
        if (micros >= 1_000) {
            return String.format(Locale.ROOT, "%.2fms", micros / 1000.0);
        }
        return micros + "µs";
    }

    private static String formatEpochMillis(long millis) {
        if (millis <= 0) {
            return "-";
        }
        try {
            if (millis < 100_000_000_000L) {
                millis *= 1000L;
            }
            return TIME_FORMATTER.format(Instant.ofEpochMilli(millis));
        } catch (Exception e) {
            return String.valueOf(millis);
        }
    }

    private static long extractLongFromMap(Map<?, ?> map, String... keys) {
        if (map == null) return 0L;
        for (String k : keys) {
            Object val = map.get(k);
            if (val instanceof Number num) {
                return num.longValue();
            } else if (val instanceof String s) {
                try {
                    return Long.parseLong(s.trim());
                } catch (Exception ignored) {}
            }
        }
        return 0L;
    }
}
