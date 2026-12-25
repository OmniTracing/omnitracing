package io.omnitracing.observation.observequeryservice.model.log;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 结构化日志查询请求（对接 observe-data-server /v1/api_server/log/v2/query）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogStructuredQueryRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 微服务名称（如 ice_agent.agent）
     */
    private String serviceName;

    /**
     * 命名空间/环境（必填，如 prod, test）
     */
    private String namespace;

    /**
     * 节点 IP 或实例 ID（映射 service.instance.id / service_ip）
     */
    private String instanceId;

    /**
     * 原生查询表达式 / 多短语检索（如 _msg: "code:200" AND _msg: "下单"）
     */
    private String query;

    /**
     * 结构化属性过滤树（支持 AND/OR/NOT 逻辑与多种操作符）
     */
    private FilterGroup filterGroup;

    /**
     * 起始时间戳（毫秒级 Unix 时间戳）
     */
    private Long start;

    /**
     * 结束时间戳（毫秒级 Unix 时间戳）
     */
    private Long end;

    /**
     * 返回条数限制，默认 50，最大 1000
     */
    @Builder.Default
    private int limit = 50;

    /**
     * 分页偏移量，默认 0
     */
    @Builder.Default
    private int offset = 0;

    /**
     * 排序方式：0: asc, 1: desc (默认 1，最新优先)
     */
    @Builder.Default
    private int sortType = 1;
}
