package io.omnitracing.observation.core.web.request;


import lombok.Data;

/**
 *
 * 1. 基础查询参数部分
 * 2. 过滤逻辑部分
 * 3. 管道逻辑部分
 * 4. 分页 & 排序 & Offset 部分
 *
 *
 * {
 *   "searchTerms": ["error", "warning"],
 *   "fieldFilters": [
 *     {
 *       "field": "log.level",
 *       "operator": "EQUALS",
 *       "value": "error"
 *     },
 *     {
 *       "field": "app",
 *       "operator": "IN",
 *       "values": ["api-server", "database"]
 *     },
 *     {
 *       "field": "duration",
 *       "operator": "GREATER_THAN",
 *       "value": "100ms"
 *     }
 *   ],
 *   "logicalGroup": {
 *     "operator": "AND",
 *     "groups": [
 *       {
 *         "operator": "OR",
 *         "filters": [
 *           {"field": "serviceA:error"},
 *           {"field": "serviceB:error"}
 *         ]
 *       },
 *       {
 *         "operator": "NOT",
 *         "filters": [
 *           {"field": "debug"}
 *         ]
 *       }
 *     ]
 *   },
 *   "streamFilter": {
 *     "labels": [
 *       {"key": "app", "operator": "=", "value": "nginx"},
 *       {"key": "env", "operator": "=", "value": "production"}
 *     ]
 *   },
 *   "pipes": [
 *     {
 *       "type": "EXTRACT",
 *       "params": {
 *         "pattern": "user_id=(<user_id>)",
 *         "sourceField": "_msg"
 *       }
 *     },
 *     {
 *       "type": "STATS",
 *       "params": {
 *         "groupBy": ["host", "path"],
 *         "functions": [
 *           {"name": "COUNT", "alias": "hits"},
 *           {"name": "AVG", "field": "duration", "alias": "avg_duration"}
 *         ]
 *       }
 *     },
 *     {
 *       "type": "SORT",
 *       "params": {
 *         "fields": [
 *           {"name": "hits", "direction": "DESC"}
 *         ],
 *         "limit": 10
 *       }
 *     }
 *   ]
 * }
 *
 *
 * TODO 支持统计管道 类似 awk |
 *  支持日志告警频率查询
 */
@Data
public class LogQueryRequest extends LogQueryBaseRequest {

    /**
     * 上下文查询示例:
     * stream_context pipe before 10:
     * query = _stream_id:000000000000000060b90a70bc73d6ce2ce6aa7a562e45ab _time: "2025-12-08T12:14:03.505Z" | stream_context before 10 | sort by (_time) desc
     *
     * stream_context pipe after 10:
     * query = _stream_id:000000000000000060b90a70bc73d6ce2ce6aa7a562e45ab _time: "2025-12-08T12:14:03.505Z" | stream_context after 10 | sort by (_time) desc
     */

    /**
     * 默认查询范围控制
     */
    // 服务名/监控目标标识 service.name
//    private String serviceName;
    // 环境 service.namespace
//    private String namespace;

    /**
     * TODO Must: 底层查询时间格式为 UTC, 构造器负责完成时间格式转换 和 QL 组装
     */
    private int limit = 50;

    // 高亮提示
    private boolean highlight;

    /**
     * 排序方式:    0: asc ; 1: desc,
     * 表现形式:    " | sort by (_time) desc"
     */
    private int sortType = 1;

    private int offset = 0;

    @Override
    public String toString() {
        return "LogQueryRequest{" +
                "limit=" + limit +
                ", highlight=" + highlight +
                ", sortType=" + sortType +
                ", offset=" + offset +
                ", query='" + query + '\'' +
                ", start=" + start +
                ", end=" + end +
                '}';
    }
}
