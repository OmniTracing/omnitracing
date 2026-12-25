package io.omnitracing.observation.datacollector.web.dto.tencentcloud;

import io.omnitracing.observation.datacollector.dto.req.PageQuery;
import lombok.Data;

import java.util.List;

/**
 * CDB实例列表查询参数
 * @create 2024/11/26 17:33
 */
@Data
public class CdbInstancesReq extends PageQuery {

    /**
     * 部署地域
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
