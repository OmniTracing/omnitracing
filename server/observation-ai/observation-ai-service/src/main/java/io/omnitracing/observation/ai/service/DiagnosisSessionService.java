package io.omnitracing.observation.ai.service;

import io.omnitracing.observation.ai.dto.decision.DiagnosisDecision;
import io.omnitracing.observation.ai.facade.dto.AlertEvent;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.handler.context.AnalysisContext;

/**
 * 会话与任务编排(模块 E 暴露的契约)。
 *
 * <p>M1 阶段只需公共首轮({@code session_type=PUBLIC_INITIAL});
 * 个人追问分支由 M3 模块 N 扩展 {@code createPersonalBranch(...)}。</p>
 *
 * <p><b>事务边界:</b>本接口实现需在主链路事务内被调用;实现内部 catch
 * {@code DuplicateKeyException} 后回查 active 会话返回,不外抛。</p>
 *
 * @since M1.5 (Story 135358488 模块 E)
 */
public interface DiagnosisSessionService {

    /**
     * 创建或复用公共首轮诊断会话。
     *
     * <ul>
     *   <li>当 {@code decision.shouldTrigger()} 时:新建 {@code diagnosis_session}
     *       (status=PENDING, attempt_no=1, is_active=1, conversation_id=UUID),
     *       同一事务写首轮 system message,投递 {@code diagnosis_agent_task}。</li>
     *   <li>当 {@code decision.isReuse()} 时:返回 decision.linkedSessionId 对应的 session.id,
     *       不重复创建。</li>
     *   <li>并发冲突({@code DuplicateKeyException} on uk_public_active):
     *       回查现有 active 会话返回,日志 warn 含 traceId。</li>
     * </ul>
     *
     * @param analysisContext
     * @return 新建/复用的 ai_session_id(varchar(64))
     */
    String createPublicInitial(AnalysisContext analysisContext);
}
