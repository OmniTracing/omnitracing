package io.omnitracing.observation.ai.service;

import io.omnitracing.observation.ai.dto.decision.DiagnosisDecision;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;

/**
 * 决策引擎(模块 D 暴露的契约)。
 *
 * <p>决策顺序固定不可调换:</p>
 * <ol>
 *   <li>{@code incidentId} 已有 active 公共会话 → REUSE(linkedSessionId)</li>
 *   <li>DB 规则按 priority 升序首条命中 → 按 action 输出</li>
 *   <li>兜底 → IGNORE(NO_RULE_MATCH)</li>
 * </ol>
 *
 * <p>总开关由 {@code RuleFilterHandler} 处理；TRIGGER 结果随后由
 * {@code RateLimiterHandler} 执行并发和 QPM 限流，并落最终 decision_record 审计表。
 * 归一化失败(parse_failed)在 {@code AlertIngestServiceImpl} 入口层 catch 处理,不走本接口。</p>
 *
 * @since M1.4 (Story 135358488 模块 D)
 */
public interface DiagnosisDecisionService {

    /**
     * 对一条故障分析 DTO 做决策。
     *
     * @param incidentAnalysisDTO Kafka 消息体反序列化的故障 DTO
     * @return 决策结果(永不为 null)
     */
    DiagnosisDecision decide(IncidentAnalysisDTO incidentAnalysisDTO);
}
