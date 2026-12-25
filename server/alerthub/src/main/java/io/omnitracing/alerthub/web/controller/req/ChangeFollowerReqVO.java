package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/2/22 11:20
 * @description 故障跟进人变更请求VO
 */
@Data
public class ChangeFollowerReqVO {

    private String incidentId;

    private List<String> followers;
}
