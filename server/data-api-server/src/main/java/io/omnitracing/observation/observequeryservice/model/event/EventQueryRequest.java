package io.omnitracing.observation.observequeryservice.model.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 事件查询请求模型
 * 接口: GET /report/api/events/app-events/
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventQueryRequest {

    /**
     * 起始时间（秒级时间戳）
     */
    private Long startTime;

    /**
     * 结束时间（秒级时间戳）
     */
    private Long endTime;

    /**
     * 服务名称，对应下游 app_name
     */
    private String serviceName;

    /**
     * 环境
     */
    private String env;

    /**
     * 页码
     */
    private Integer page;

    /**
     * 每页数量
     */
    private Integer pageSize;

    /**
     * 事件来源
     */
    private String source;
}
