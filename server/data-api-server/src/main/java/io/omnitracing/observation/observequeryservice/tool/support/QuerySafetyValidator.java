package io.omnitracing.observation.observequeryservice.tool.support;

import org.springframework.stereotype.Component;

/**
 * 查询安全守卫：强校验限定维度，防止 Big Query 扫描拖垮底层存储
 */
@Component
public class QuerySafetyValidator {

    public static final long MAX_LOG_TRACE_DURATION_SECONDS = 7200L;    // 日志/链路最大 2 小时
    public static final long MAX_METRIC_DURATION_SECONDS = 86400L;      // 指标最大 24 小时
    public static final int MAX_LOG_LIMIT = 100;
    public static final int DEFAULT_LOG_LIMIT = 20;
    public static final int MAX_TRACE_LIMIT = 50;
    public static final int DEFAULT_TRACE_LIMIT = 10;

    /**
     * 校验日志查询（支持通过 traceId 跨服务穿透查询）
     */
    public ValidationResult validateLogQuery(String serviceName, String namespace, String traceId, TimeRange timeRange, Integer limit) {
        boolean hasTraceId = traceId != null && !traceId.trim().isEmpty();
        if (!hasTraceId && (serviceName == null || serviceName.trim().isEmpty())) {
            return ValidationResult.reject(
                    "缺少必要限定参数: 未指定 traceId 时，serviceName 不能为空",
                    "请补充具体的目标微服务名称（如 serviceName='auth-service'），或直接提供 traceId 进行全链路日志穿透排障"
            );
        }
        if (namespace == null || namespace.trim().isEmpty()) {
            return ValidationResult.reject(
                    "缺少必要限定参数: namespace 不能为空",
                    "请补充具体命名空间/部署环境，例如: namespace='prod' 或 namespace='test'"
            );
        }
        if (timeRange != null && timeRange.getDurationSeconds() > MAX_LOG_TRACE_DURATION_SECONDS) {
            return ValidationResult.reject(
                    "单次日志查询时间跨度不能超过 2 小时（当前跨度为 " + (timeRange.getDurationSeconds() / 3600.0) + " 小时）",
                    "请缩小时间窗口，建议使用 duration='15m' 或 duration='1h' 进行分段聚焦排查"
            );
        }
        int resolvedLimit = (limit == null || limit <= 0) ? DEFAULT_LOG_LIMIT : Math.min(limit, MAX_LOG_LIMIT);
        return ValidationResult.pass(resolvedLimit);
    }

    /**
     * 校验日志查询（兼容旧重载）
     */
    public ValidationResult validateLogQuery(String serviceName, String namespace, TimeRange timeRange, Integer limit) {
        return validateLogQuery(serviceName, namespace, null, timeRange, limit);
    }

    /**
     * 校验链路追踪列表查询
     */
    public ValidationResult validateTraceQuery(String serviceName, String namespace, TimeRange timeRange, Integer limit) {
        ValidationResult common = validateServiceAndNamespace(serviceName, namespace);
        if (!common.isValid()) {
            return common;
        }
        if (timeRange != null && timeRange.getDurationSeconds() > MAX_LOG_TRACE_DURATION_SECONDS) {
            return ValidationResult.reject(
                    "单次链路查询时间跨度不能超过 2 小时（当前跨度为 " + (timeRange.getDurationSeconds() / 3600.0) + " 小时）",
                    "请缩小时间窗口，建议指定异常发生的准确前后 15~30 分钟时间段重新检索"
            );
        }
        int resolvedLimit = (limit == null || limit <= 0) ? DEFAULT_TRACE_LIMIT : Math.min(limit, MAX_TRACE_LIMIT);
        return ValidationResult.pass(resolvedLimit);
    }

    /**
     * 校验指标查询
     */
    public ValidationResult validateMetricQuery(String serviceName, String namespace, TimeRange timeRange) {
        ValidationResult common = validateServiceAndNamespace(serviceName, namespace);
        if (!common.isValid()) {
            return common;
        }
        if (timeRange != null && timeRange.getDurationSeconds() > MAX_METRIC_DURATION_SECONDS) {
            return ValidationResult.reject(
                    "单次指标时序查询跨度不能超过 24 小时（当前跨度为 " + (timeRange.getDurationSeconds() / 3600.0) + " 小时）",
                    "请缩小时间窗口（如 duration='1h' 或 '6h'），或提高 step 聚合步长以防止过密时序数据传输"
            );
        }
        return ValidationResult.pass(0);
    }

    /**
     * 基础必填限定维度校验
     */
    public ValidationResult validateServiceAndNamespace(String serviceName, String namespace) {
        if (serviceName == null || serviceName.trim().isEmpty()) {
            return ValidationResult.reject(
                    "缺少必要限定参数: serviceName 不能为空",
                    "必须明确指定需要诊断排查的具体服务名称（如 serviceName='user-service'），禁止全集群无服务无界扫描"
            );
        }
        if (namespace == null || namespace.trim().isEmpty()) {
            return ValidationResult.reject(
                    "缺少必要限定参数: namespace 不能为空",
                    "必须明确指定目标环境或命名空间（如 namespace='prod' 或 'test'），禁止跨租户扩散扫描"
            );
        }
        return ValidationResult.pass(0);
    }
}
