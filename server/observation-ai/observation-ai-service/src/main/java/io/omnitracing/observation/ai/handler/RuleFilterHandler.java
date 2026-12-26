package io.omnitracing.observation.ai.handler;

import io.omnitracing.observation.ai.annotation.HandlerOrder;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.dto.decision.DiagnosisDecision;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.handler.abst.AbstractAnalysisHandler;
import io.omnitracing.observation.ai.handler.context.AnalysisContext;
import io.omnitracing.observation.ai.service.DiagnosisDecisionService;
import io.omnitracing.observation.ai.service.impl.DiagnosisDecisionRecordService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 规则决策处理器(责任链 order=1)。
 *
 */
@Slf4j
@Component
@HandlerOrder(value = 1, name = "规则决策处理器")
public class RuleFilterHandler extends AbstractAnalysisHandler {

    @Resource
    private DiagnosisDecisionService decisionService;

    @Resource
    private DiagnosisDecisionRecordService decisionRecordService;

    @Resource
    private DiagnosisAppConfig diagnosisAppConfig;

    @Override
    protected boolean doHandle(AnalysisContext ctx) {
        ctx.setStepName(this.getName());
        IncidentAnalysisDTO incidentAnalysisDTO = ctx.getIncidentAnalysisDTO();
        AssertUtils.notNull(incidentAnalysisDTO, "incidentAnalysisDTO is null");

        // 总开关关闭
        if (!diagnosisAppConfig.isEnabled()) {
            log.warn("diagnosis is disabled,incidentId:{}", incidentAnalysisDTO.getIncidentId());
            recordSkip(ctx);
            return false;
        }

        // 决策判断
        DiagnosisDecision decision;
        try {
            decision = decisionService.decide(incidentAnalysisDTO);
        } catch (RuntimeException e) {
            log.error("[rule-filter] diagnosis decision failed, incidentId={}",
                    incidentAnalysisDTO.getIncidentId(), e);
            throw e;
        }

        if (decision == null || decision.getDecision() == null) {
            log.info("[rule-filter] decision is null, incidentAnalysisDTO={}", incidentAnalysisDTO);
            recordSkip(ctx);
            return false;
        }

        ctx.setDecision(decision);

        if (decision.shouldTrigger()) {
            return true;
        }

        // REUSE / IGNORE 决策不触发新的 Agent 诊断：立即落审计记录并短路后续责任链，防止重复调用大模型
        decisionRecordService.saveDecision(incidentAnalysisDTO, decision);
        if (decision.isReuse()) {
            ctx.setAiConversationId(decision.getLinkedSessionId());
        } else {
            recordSkip(ctx);
        }
        return false;
    }
}