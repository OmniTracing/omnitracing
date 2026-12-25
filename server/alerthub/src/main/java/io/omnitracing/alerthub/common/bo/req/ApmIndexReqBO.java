package io.omnitracing.alerthub.common.bo.req;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/2/28 20:34
 * @description apm指标查询BO
 */
@Data
public class ApmIndexReqBO {

    private String serviceName;

    private List<String> serviceNameList;

    private Long startTime;

    private Long endTime;
}
