package io.omnitracing.observation.ai.service.diagnosis.client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Map;

/**
 * 流式事件上下文，由 KnotAgentClient 在解析 SSE 事件后注入，
 * 供 AgentStreamHandler 回调时获取 rawEvent、messageId、offset 等信息。
 *
 * <p>前端通过 SSE 收到的数据将以此对象序列化后的 JSON 格式呈现，
 * 包含 type、timestamp、rawEvent、messageId、delta、offset 字段。</p>
 *
 * @date 2026/7/8
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class StreamEventContext implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 事件类型，如 TEXT_MESSAGE_CONTENT / THINKING_DELTA */
    private String type;

    /** 事件时间戳(秒) */
    private long timestamp;

    /** Knot 远端返回的原始事件数据 */
    private Map<String, Object> rawEvent;

    /** Knot 远端返回的最新 message_id */
    private String messageId;

    /** 文本增量 */
    private String delta;

    /** 流式事件的偏移量(序号) */
    private int offset;
}
