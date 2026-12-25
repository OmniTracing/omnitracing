package io.omnitracing.alerthub.common.bo.req;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/3/12 16:43
 * @description 故障负责人查询BO
 */
@Data
public class HisIncidentResponderReqBO {

    private String responder;

    private List<String> responderList;

    private Long startTime;

    private Long endTime;

    private Integer offset;
}
