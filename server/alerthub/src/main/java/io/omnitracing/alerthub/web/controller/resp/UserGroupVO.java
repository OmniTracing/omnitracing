package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

/**
 * @create 2024/2/26 17:17
 * @description
 */
@Data
public class UserGroupVO {

    /**
     * 业务组id
     */
    private Integer id;

    /**
     * 业务组名称
     */
    private String name;

    /**
     * 企业微信查询组别id
     */
    private Integer groupId;
}
