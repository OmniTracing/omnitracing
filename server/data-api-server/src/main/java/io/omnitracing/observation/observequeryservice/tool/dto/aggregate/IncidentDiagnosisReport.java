package io.omnitracing.observation.observequeryservice.tool.dto.aggregate;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.observequeryservice.tool.dto.topology.TopologyResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 故障快速定界诊断报告
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentDiagnosisReport {

    private String incidentId;
    private String serviceName;
    private String namespace;
    private Long alertTimestamp;
    private String alertName;
    private String diagnosticDossier;

    /**
     * 故障前后 30 分钟发生的变更事件
     */
    private List<?> correlatedChanges;

    /**
     * 故障发生时刻前后的异常错误日志
     */
    private List<LogDataResp> correlatedErrorLogs;

    /**
     * 下游拓扑依赖服务
     */
    private TopologyResult topology;

    /**
     * 根因嫌疑推断结论
     */
    private List<String> suspectedRootCauses;
}
