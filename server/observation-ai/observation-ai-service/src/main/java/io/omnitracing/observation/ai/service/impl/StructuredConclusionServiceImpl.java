package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.common.base.exception.BusinessException;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.enums.AnalysisStatusEnum;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.StructuredConclusionService;
import io.omnitracing.observation.ai.service.diagnosis.client.DiagnosisWorkflowClient;
import io.omnitracing.observation.ai.utils.AssertUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.concurrent.Executor;

/** 结构化结论服务。 */
@Slf4j
@Service
public class StructuredConclusionServiceImpl implements StructuredConclusionService {

    @Resource
    private DiagnosisAppConfig config;

    @Resource
    private DiagnosisWorkflowClient workflowClient;

    @Resource
    private AiIncidentAnalysisRecordService recordService;

    @Resource(name = "diagnosis-workflow-runner")
    private Executor workflowExecutor;

    @Override
    public void triggerAsync(String aiConversationId) {
        if (!config.isWorkflowEnabled()) {
            return;
        }
        try {
            workflowExecutor.execute(() -> doGenerateBestEffort(aiConversationId));
        } catch (RuntimeException ex) {
            log.warn("[workflow-async] submit failed, aiConversationId={}",
                    aiConversationId, ex);
        }
    }

    /** 异步生成失败不影响主链路。 */
    private void doGenerateBestEffort(String aiConversationId) {
        try {
            AiIncidentAnalysisRecord record = recordService.getByAiSessionId(aiConversationId);
            if (!isEligible(record)) {
                return;
            }
            String result = workflowClient.runFullReport(record.getAnalysisSummary());
            int affected = recordService.saveWorkflowResult(aiConversationId, result);
            if (affected != 1) {
                log.warn("[workflow-async] result not saved, aiConversationId={}",
                        aiConversationId);
            }
        } catch (Exception ex) {
            log.warn("[workflow-async] generation failed, aiConversationId={}",
                    aiConversationId, ex);
        }
    }

    @Override
    public String generateManually(String incidentId, String operator) {
        AssertUtils.notBlank(incidentId, "incidentId不能为空");
        AssertUtils.notBlank(operator, "operator不能为空");

        AiIncidentAnalysisRecord record = recordService.getByIncidentId(incidentId);
        AssertUtils.notNull(record, "分析记录不存在");
        AssertUtils.isTrue(AnalysisStatusEnum.DONE.getCode().equals(record.getAiAnalysisStatus()),
                "故障分析状态非DONE,无法生成结构化结论");
        AssertUtils.isTrue(StringUtils.isNotBlank(record.getAnalysisSummary()),
                "分析摘要为空,无法生成结构化结论");
        AssertUtils.isTrue(StringUtils.isBlank(record.getSimplificationSummary()),
                "结构化结论已存在,无需重复生成");

        String aiConversationId = record.getAiConversationId();
        String result = workflowClient.runFullReport(record.getAnalysisSummary(), operator);
        int affected = recordService.saveWorkflowResult(aiConversationId, result);
        if (affected == 1) {
            return result;
        }

        AiIncidentAnalysisRecord latest = recordService.getByAiSessionId(aiConversationId);
        if (latest != null && StringUtils.isNotBlank(latest.getSimplificationSummary())) {
            return latest.getSimplificationSummary();
        }
        throw new BusinessException("WORKFLOW_RESULT_SAVE_FAILED",
                "结构化结论保存失败，请稍后重试");
    }

    private boolean isEligible(AiIncidentAnalysisRecord record) {
        return record != null
                && AnalysisStatusEnum.DONE.getCode().equals(record.getAiAnalysisStatus())
                && StringUtils.isNotBlank(record.getAnalysisSummary())
                && StringUtils.isBlank(record.getSimplificationSummary());
    }
}
