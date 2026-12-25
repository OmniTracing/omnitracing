package io.omnitracing.observation.ai.handler;

import io.omnitracing.observation.ai.annotation.HandlerOrder;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.dto.decision.DiagnosisDecision;
import io.omnitracing.observation.ai.enums.DiagnosisDecisionEnum;
import io.omnitracing.observation.ai.enums.SkipReasonCode;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.handler.abst.AbstractAnalysisHandler;
import io.omnitracing.observation.ai.handler.context.AnalysisContext;
import io.omnitracing.observation.ai.service.DiagnosisRateLimiterService;
import io.omnitracing.observation.ai.service.impl.DiagnosisDecisionRecordService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 自动诊断限流处理器（责任链 order=2）。
 *
 * <p>限流分两阶段，先轻后重：
 * <ol>
 *   <li>QPM 速率限流：通过 GCRA 滑动窗口拒绝超频请求，不消耗任何并发资源</li>
 *   <li>Agent 并发限流：QPM 放行后再申请并发槽位，槽位满则拒绝</li>
 * </ol>
 *
 * <p>仅对 TRIGGER 决策执行限流；REUSE/IGNORE 决策不调用 Knot，通过 {@link #shouldHandle} 跳过本 Handler，
 * 避免错误消耗限流配额。</p>
 *
 * @since M1.7
 */
@Slf4j
@Component
@HandlerOrder(value = 2, name = "自动诊断限流处理器")
public class RateLimiterHandler extends AbstractAnalysisHandler {

    @Resource
    private DiagnosisRateLimiterService rateLimiterService;

    @Resource
    private DiagnosisDecisionRecordService decisionRecordService;

    /**
     * 仅 TRIGGER 决策需要 Agent 并发控制；REUSE/IGNORE 不调 Knot，跳过。
     */
    @Override
    protected boolean shouldHandle(AnalysisContext ctx) {
        DiagnosisDecision decision = ctx.getDecision();
        return decision != null && decision.shouldTrigger();
    }

    @Override
    protected boolean doHandle(AnalysisContext ctx) {
        ctx.setStepName(this.getName());
        IncidentAnalysisDTO incidentAnalysisDTO = ctx.getIncidentAnalysisDTO();
        DiagnosisDecision decision = ctx.getDecision();

        // 第一阶段：QPM 速率限流（先轻量拒绝）
        if (!rateLimiterService.tryAcquire()) {
            markLimited(decision, "QPM limit reached");
            decisionRecordService.saveDecision(incidentAnalysisDTO, decision);
            log.info("[rate-limit] QPM limit reached, ruleId={}, incidentId={}",
                    decision.getHitRuleId(), incidentAnalysisDTO.getIncidentId());
            recordSkip(ctx);
            return false;
        }

        try {
            decisionRecordService.saveDecision(incidentAnalysisDTO, decision);
            return true;
        } catch (RuntimeException ex) {
            throw ex;
        }
    }

    private void markLimited(DiagnosisDecision decision, String description) {
        decision.setDecision(DiagnosisDecisionEnum.LIMITED);
        decision.setSkipReasonCode(SkipReasonCode.RATE_LIMITED);
        decision.setSkipReasonDesc(description);
    }
}