package io.omnitracing.observation.ai.dto.chat;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.util.Map;

/**
 * @date 2026/7/8
 * @description 节点SSE事件对象
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class KnotSseEventObj {

    private String type;
    private Long timestamp;
    private Map<String, Object> rawEvent;
    private String stepName;
    private Integer offset;
    private String delta;
    private String content;
    private String threadId;
    private String runId;
    private String messageId;
    private String role;
    private String toolCallId;
    private String toolCallName;
    private String parentMessageId;
    private Long durationMs;
    private Boolean isError;
}
