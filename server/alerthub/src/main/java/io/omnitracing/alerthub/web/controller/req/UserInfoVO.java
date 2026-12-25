package io.omnitracing.alerthub.web.controller.req;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;

/**
 * @create 2024/1/14 10:07
 * @description
 */
@Data
public class UserInfoVO {

    @JSONField(name = "LoginName")
    private String loginName;

    @JSONField(name = "Ticket")
    private String ticket;

    @JSONField(name = "ChineseName")
    private String chineseName;

    @JSONField(name = "ProcessName")
    private String processName;

    @JSONField(name = "ProcessIssuer")
    private String processIssuer;

    @JSONField(name = "StaffId")
    private Integer staffId;

    @JSONField(name = "Expiration")
    private String expiration;

    @JSONField(name = "IssueDate")
    private String issueDate;

    @JSONField(name = "DeptName")
    private String deptName;

    @JSONField(name = "ProcessHash")
    private String processHash;

    @JSONField(name = "DeptId")
    private Integer deptId;

    @JSONField(name = "key")
    private String key;

    @JSONField(name = "projectId")
    private Integer projectId;

}
