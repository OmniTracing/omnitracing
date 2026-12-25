package io.omnitracing.alerthub.dto.operate;

import io.omnitracing.alerthub.OperateAuditTypeEnum;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 操作日志基本信息，必填
 * @create 2024/1/12 15:03
 */
@Data
@Accessors(chain = true)
public class AuditBaseInfo {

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
    private OperateAuditTypeEnum type;

    @Override
    public String toString() {
        return "AuditBaseInfo{" +
                "creatorId='" + creatorId + '\'' +
                ", accountId='" + accountId + '\'' +
                ", refId='" + refId + '\'' +
                ", type=" + type +
                '}';
    }
}
