package io.omnitracing.observation.datacollector.web.dto.tencentcloud;

import io.omnitracing.observation.datacollector.dto.req.PageQuery;
import lombok.Data;

import java.util.List;

/**
 * @create 2024/12/4 15:40
 */
@Data
public class RedisInstancesReq extends PageQuery {

    /**
     * ip
     */
    private String ip;

    /**
     * 可用区
     */
    private String region;

    /**
     * 实例 ID
     */
    private List<String> instanceIds;
}
