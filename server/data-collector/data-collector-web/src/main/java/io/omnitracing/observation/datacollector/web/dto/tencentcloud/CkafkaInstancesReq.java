package io.omnitracing.observation.datacollector.web.dto.tencentcloud;

import io.omnitracing.observation.datacollector.dto.req.PageQuery;
import lombok.Data;

import java.util.List;

/**
 * CKafka 实例列表查询请求
 *
 * @create 2026/8/25 16:49
 */
@Data
public class CkafkaInstancesReq extends PageQuery {

    /**
     * 可用区
     */
    private String region;

    /**
     * ip
     */
    private String ip;

    /**
     * 实例 ID
     */
    private String instanceId;
}
