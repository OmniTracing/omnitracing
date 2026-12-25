package io.omnitracing.observation.ai.handler.context;

import io.omnitracing.observation.ai.dto.decision.DiagnosisDecision;
import io.omnitracing.observation.ai.entity.AlertRecordPO;
import io.omnitracing.observation.ai.facade.dto.AlertSourceMeta;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 故障分析上下文,在责任链中传递数据和控制流程。
 *
 * @date 2026/6/23
 * @since M1.7 强类型字段扩展
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AnalysisContext {

    /**
     * 当前步骤名称。
     */
    private String stepName;

    /**
     * 故障分析 DTO(Kafka 消息体反序列化)。
     */
    private IncidentAnalysisDTO incidentAnalysisDTO;

    /**
     * 入口元信息(kafka/webhook + source + receivedAt)。
     */
    private AlertSourceMeta sourceMeta;

    /**
     * PersistAlertHandler 产出:落库后的 alert_record(含 id)。
     */
    private AlertRecordPO alertRecord;

    /**
     * RuleFilterHandler 产出:决策结果。
     */
    private DiagnosisDecision decision;

    /**
     * SessionHandler 产出:和第三方平台的AI对话记录id(TRIGGER 新建 / REUSE 复用)。
     */
    private String aiConversationId;

    /**
     * 是否中断链路。
     */
    @Builder.Default
    private boolean isBreak = false;

    /**
     * 上下文扩展数据(向后兼容,优先用强类型字段)。
     */
    @Builder.Default
    private Map<String, Object> attributes = new ConcurrentHashMap<>();

    // ---------- 便捷方法 ----------

    public void addAttribute(String key, Object value) {
        attributes.put(key, value);
    }

    public Object getAttribute(String key) {
        return attributes.get(key);
    }

}