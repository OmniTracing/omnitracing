package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;


/**
 * @create 2024/1/12 14:25
 * @description
 */
@Data
@TableName("user_group")
public class UserGroupPO {

    private Integer id;
    private String name;
    private String note;
    //业务查询使用的组别id
    private Integer qywxGroupId;
    protected Long createAt;
    protected String createBy;
    protected Long updateAt;
    protected String updateBy;

}
