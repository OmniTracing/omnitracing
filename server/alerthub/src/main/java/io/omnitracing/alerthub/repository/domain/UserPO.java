package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * @create 2023/12/27 16:38
 * @description
 */
@TableName("users")
@Data
public class UserPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 企业微信英文名
     */
    private String username;

    /**
     * 昵称
     */
    private String nickname;

    /**
     * 手机号
     */
    private String phone;

    /**
     * 邮件
     */
    private String email;

    /**
     * 头像
     */
    private String portrait;

    /**
     * 角色
     */
    private String roles;

    private String contacts;

    private Integer maintainer;

}
