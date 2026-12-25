package io.omnitracing.observation.ai.dto.chat;

import lombok.Data;

import java.util.Map;

/**
 * @date 2026/7/8
 * @description 节点SSE事件对象
 */
@Data
public class KnotSseEventObj {

    private String type;
    private Long timestamp;
    private Map<String, Object> rawEvent;
    private String stepName;
    private Integer offset;
    private String delta;
}
