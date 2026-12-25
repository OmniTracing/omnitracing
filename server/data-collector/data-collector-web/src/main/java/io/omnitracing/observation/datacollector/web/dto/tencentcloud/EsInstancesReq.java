package io.omnitracing.observation.datacollector.web.dto.tencentcloud;

import io.omnitracing.observation.datacollector.dto.req.PageQuery;
import lombok.Data;

import java.util.List;

/**
 * @create 2025/2/18 14:44
 */
@Data
public class EsInstancesReq extends PageQuery {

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
    private List<String> instanceIds;
}
