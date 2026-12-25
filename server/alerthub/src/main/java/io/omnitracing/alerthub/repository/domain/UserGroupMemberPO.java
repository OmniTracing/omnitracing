package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * @create 2024/1/12 14:23
 * @description
 */
@TableName("user_group_member")
@Data
public class UserGroupMemberPO {

    private Integer id;

    private Long groupId;

    private Long userId;
}
