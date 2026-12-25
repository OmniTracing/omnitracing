package io.omnitracing.observation.observequeryservice.tool.support;

import org.springframework.stereotype.Component;

/**
 * VictoriaLogs 受控查询语句构建器：防止模型自由拼装注入与语法幻觉
 * 严格按照 VictoriaLogs LogsQL 与 OpenTelemetry 属性规范构建
 */
@Component
public class LogQueryBuilder {

    /**
     * 构建受控的 VictoriaLogs 查询语句
     *
     * @param serviceName 服务名称
     * @param namespace   命名空间
     * @param keyword     关键词（可选）
     * @param logLevel    日志级别（可选）
     * @return 合规的 VictoriaLogs LogsQL 查询字符串
     */
    public String buildQuery(String serviceName, String namespace, String keyword, String logLevel) {
        String safeService = escape(serviceName != null ? serviceName.trim() : "");
        String safeNamespace = escape(namespace != null ? namespace.trim() : "");

        StringBuilder sb = new StringBuilder();
        // 核心必须条件：service.name 与 service.namespace
        sb.append("service.name: \"").append(safeService).append("\"")
                .append(" AND service.namespace: \"").append(safeNamespace).append("\"");

        // 日志级别过滤 (severity)
        if (logLevel != null && !logLevel.trim().isEmpty()) {
            String safeLevel = escape(logLevel.trim().toUpperCase());
            sb.append(" AND severity: \"").append(safeLevel).append("\"");
        }

        // 关键词过滤
        if (keyword != null && !keyword.trim().isEmpty()) {
            String safeKeyword = escape(keyword.trim());
            sb.append(" AND \"").append(safeKeyword).append("\"");
        }

        return sb.toString();
    }

    private String escape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
