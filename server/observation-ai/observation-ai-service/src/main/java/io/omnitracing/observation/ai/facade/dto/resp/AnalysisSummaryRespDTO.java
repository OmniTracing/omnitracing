package io.omnitracing.observation.ai.facade.dto.resp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * @date 2026/7/10
 * @description 分析总结响应DTO
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AnalysisSummaryRespDTO implements Serializable {

    /** 原始诊断摘要。 */
    private String summary;

    /** Dify workflow 生成并持久化的结构化结论 JSON；尚未生成时为 null。 */
    private String simplificationSummary;

}
