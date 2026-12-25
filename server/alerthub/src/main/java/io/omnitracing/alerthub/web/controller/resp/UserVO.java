package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

/**
 * @create 2024/2/22 15:53
 * @description
 */
@Data
public class UserVO {

    private Long id;

    /**
     * 企业微信英文名
     */
    private String username;

    /**
     * 邮件
     */
    private String email;

    /**
     * 头像
     */
    private String portrait;
}
