package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * @date 2026/7/10
 * @description AI诊断报告
 */
@Data
public class AnalysisSummaryVO {

    /**
     * 分析总结
     */
    private String analysisSummary;

    /**
     * 简化总结-简化过后的总结
     */
    private SimplificationSummary simplificationSummary;

    @Data
    public static class SimplificationSummary{

        /**
         * 可信度
         */
        private String confidence;

        /**
         * 故障摘要
         */
        private String alertDigest;

        /**
         * 故障根因
         */
        private String directCause;

        /**
         * 关键证据
         */
        private List<String> keyEvidence;

        /**
         * 推荐措施
         */
        private List<String> recommendations;

    }
}
