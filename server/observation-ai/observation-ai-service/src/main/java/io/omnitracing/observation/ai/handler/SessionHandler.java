package io.omnitracing.observation.ai.handler;

import io.omnitracing.observation.ai.annotation.HandlerOrder;
import io.omnitracing.observation.ai.dto.decision.DiagnosisDecision;
import io.omnitracing.observation.ai.handler.abst.AbstractAnalysisHandler;
import io.omnitracing.observation.ai.handler.context.AnalysisContext;
import io.omnitracing.observation.ai.service.AgentRuntimeService;
import io.omnitracing.observation.ai.service.DiagnosisSessionService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 会话创建处理器(责任链 order=4,末节点)。
 *
 * @since M1.7 (Story 135358488 责任链承载主链路)
 */
@Slf4j
@Component
@HandlerOrder(value = 3, name = "会话创建处理器")
public class SessionHandler extends AbstractAnalysisHandler {

    @Resource
    private DiagnosisSessionService sessionService;

    @Resource
    private AgentRuntimeService agentRuntimeService;

    @Override
    protected boolean doHandle(AnalysisContext ctx) {
        ctx.setStepName(this.getName());
        AssertUtils.notNull(ctx.getIncidentAnalysisDTO(), " incidentAnalysisDTO is null");
        DiagnosisDecision decision = ctx.getDecision();

        if (decision == null) {
            recordSkip(ctx);
            return false;
        }

        if (!decision.shouldTrigger()) {
            if (decision.isReuse()) {
                ctx.setAiConversationId(decision.getLinkedSessionId());
                return false;
            }
            recordSkip(ctx);
            return false;
        }

        String aiConversationId = this.sessionService.createPublicInitial(ctx);
        AssertUtils.notNull(aiConversationId, "aiConversationId is null");
        ctx.setAiConversationId(aiConversationId);
        this.agentRuntimeService.submitAsync(ctx);
        return true;
    }
}
