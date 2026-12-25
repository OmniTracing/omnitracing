package io.omnitracing.alerthub.async.event;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.omnitracing.alerthub.dto.operate.AuditBaseInfo;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 审计日志事件
 *
 * @create 2023/12/25 16:14
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OperateAuditEvent implements Event {

    /**
     * 操作日志基本信息、必填
     */
    @JsonIgnore
    private AuditBaseInfo auditBaseInfo;

    @Override
    public String toString() {
        return "OperateAuditEvent{" +
                "auditBaseInfo=" + auditBaseInfo +
                '}';
    }
}
