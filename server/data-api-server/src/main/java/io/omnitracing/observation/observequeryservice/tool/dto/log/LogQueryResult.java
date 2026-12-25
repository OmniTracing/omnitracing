package io.omnitracing.observation.observequeryservice.tool.dto.log;

import io.omnitracing.observation.core.model.log.LogDataResp;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 原生日志检索结果 DTO（直连 LogDataResp，保留全量动态字段）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogQueryResult {

    private int totalReturned;
    private String serviceName;
    private String namespace;
    private String querySummary;
    private List<LogDataResp> logs;
}
