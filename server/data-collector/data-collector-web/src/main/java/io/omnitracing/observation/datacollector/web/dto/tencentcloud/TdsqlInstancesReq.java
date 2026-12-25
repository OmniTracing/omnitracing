package io.omnitracing.observation.datacollector.web.dto.tencentcloud;

import io.omnitracing.observation.datacollector.dto.req.PageQuery;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * @create 2024/12/4 15:52
 */
@Data
@Accessors(chain = true)
public class TdsqlInstancesReq extends PageQuery {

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
