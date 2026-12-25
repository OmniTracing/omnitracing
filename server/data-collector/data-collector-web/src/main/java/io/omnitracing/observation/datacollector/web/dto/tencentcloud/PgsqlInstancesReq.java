package io.omnitracing.observation.datacollector.web.dto.tencentcloud;

import io.omnitracing.observation.datacollector.dto.req.PageQuery;
import lombok.Data;

import java.util.List;

/**
 * PostgreSQL实例列表查询参数
 */
@Data
public class PgsqlInstancesReq extends PageQuery {

    /**
     * 部署地域
     */
    private String region;

    /**
     * 内网IP
     */
    private String ip;

    /**
     * 实例ID
     */
    private List<String> instanceIds;
}
