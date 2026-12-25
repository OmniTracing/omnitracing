package io.omnitracing.observation.ai.service.diagnosis.client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * SSE 推送给前端的流式事件。
 *
 * <p>由 {@code DiagnosisStreamController} 从 Redis Sorted Set 读取后封装,
 * 通过 {@code SseEmitter} 推给前端。{@code id} 为 chunk 的自增序号(seq),
 * 前端断线重连时携带该 id(作为 {@code lastSeq})即可从其后续读,不丢不重。</p>
 *
 * @since M2.0 (Story 135358488 模块 F)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StreamChunkEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** chunk 自增序号(对应 Redis ZSet 的 score),前端断线重连续读用。 */
    private String id;

    /** 事件类型,如 text_delta / thinking_delta / tool_call / complete / error。 */
    private String eventType;

    /** chunk 内容。 */
    private String content;

    /** 收到该 chunk 的时间戳(毫秒)。 */
    private Long timestamp;
}
