package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * @create 2024/2/29 16:14
 * @description 业务组和团队之间的关系
 */
@Data
@TableName("busi_group_member")
public class BusiGroupMemberPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long busiGroupId;

    private Long userGroupId;

    private String permFlag;
}
