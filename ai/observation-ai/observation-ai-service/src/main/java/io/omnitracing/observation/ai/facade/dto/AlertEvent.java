package io.omnitracing.observation.ai.facade.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 统一告警事件模型(diagnosis 域跨进程契约)。
 *
 * <p>由 Kafka 入口({@code AlertEventConsumer})和 Webhook 入口
 * ({@code WebhookAlertController})归一化生成,后续 6 步决策、会话创建、
 * Knot 调用全部以此为输入。</p>
 *
 * <p><b>契约稳定性:</b>本类在 facade 模块,跨进程被反序列化。新增字段必须
 * <b>只加不删不改语义</b>,否则会破坏历史 Kafka 消息回放。</p>
 *
 * @since M1.2 (Story 135358488 模块 C)
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AlertEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 告警事件唯一 ID(uk_alert_event);缺失由 Webhook 入口生成 UUID 回传。 */
    private String alertEventId;

    /** 故障 ID(uk_public_active 的派生键);可能为 null(归一化失败兜底)。 */
    private String incidentId;

    /** 告警源标识(如 alerthub / external-webhook / mock);用于路由 adapter。 */
    private String source;

    /** 严重等级:对齐 {@code diagnosis.alert.severity-enum}(critical/warning/info)。 */
    private String severity;

    /** 触发告警的服务名(准入策略匹配键)。 */
    private String serviceName;

    /** 告警标题(短文本,用于展示)。 */
    private String title;

    /** 告警摘要(长文本,可空)。 */
    private String summary;

    /** 事件时间戳(epoch millis);Webhook 入口未传时由 normalizer 补 now()。 */
    private Long alertTime;

    /** 业务标签;字段类型上游不稳定,统一吸收为字符串映射。 */
    @Builder.Default
    private Map<String, String> labels = new HashMap<>();

    /** 扩展字段(任意 JSON 子树);不参与决策匹配,仅持久化与回放用。 */
    @Builder.Default
    private Map<String, Object> extras = new HashMap<>();

    /** 原始消息体(JSON 字符串);失败时与 parseErrorMsg 一起落 alert_record。 */
    private String rawMessage;
}
