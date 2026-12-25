package io.omnitracing.observation.datacollector.web.dto.tencentcloud;

import io.omnitracing.observation.datacollector.dto.req.PageQuery;
import lombok.Data;

import java.util.List;

/**
 * ETCD 实例列表查询请求
 *
 * @create 2026/8/25 15:37
 */
@Data
public class EtcdInstancesReq extends PageQuery {

    /**
     * 腾讯云限制：limit must be greater than 0 less than 50
     */
    private static final Integer SIZE_LIMITATION = 50;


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

    @Override
    public void setPageSize(Integer pageSize) {
        if (pageSize != null && pageSize > SIZE_LIMITATION) {
            super.setPageSize(SIZE_LIMITATION);
            return;
        }
        super.setPageSize(pageSize);
    }
}
