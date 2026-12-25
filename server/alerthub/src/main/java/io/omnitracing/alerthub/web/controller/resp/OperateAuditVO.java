package io.omnitracing.alerthub.web.controller.resp;

import io.omnitracing.alerthub.OperateAuditTypeEnum;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 审计日志
 * @create 2024/1/12 16:55
 */
@Data
public class OperateAuditVO implements Serializable {

    /**
     * 操作人员 id
     */
    private String creatorId;

    /**
     * 关联人员 id
     */
    private String accountId;

    /**
     * 关联资源 id
     */
    private String refId;

    /**
     * 操作类型 (通知: i_notify)
     * @see OperateAuditTypeEnum
     */
    private String type;

    /**
     * 操作详情, 不同的类型对应的结构不同
     * @see OperateAuditTypeEnum
     */
    private Object detail;

    /**
     * 创建时间
     */
    private Date createAt;

    /**
     * 更新时间
     */
    private Date updateAt;

    /**
     * 更新人
     */
    private String updateBy;

}
