package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

import java.util.List;

/**
 * 标题：请求{{.to}}协助处理故障。
 */
@Data
public class AuditRspd extends OperateAuditEvent {

    /**
     * 新增分派人员ID列表
     */
    @JsonProperty("to")
    private List<Long> to;

}
