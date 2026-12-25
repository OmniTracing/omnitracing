package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

import java.util.List;

/**
 * 标题：将处理人员从{{.from}}转派为{{.to}}     From和To为PersonID，需要替换为名称，如果from本身为0，则为：指派{{.to}}为处理人员
 */
@Data
public class AuditSystemTrans extends OperateAuditEvent {

    /**
     * 更改前负责人ID
     */
    @JsonProperty("from")
    private Long from;

    /**
     * 更改后负责人
     */
    @JsonProperty("to")
    private Long to;

}
