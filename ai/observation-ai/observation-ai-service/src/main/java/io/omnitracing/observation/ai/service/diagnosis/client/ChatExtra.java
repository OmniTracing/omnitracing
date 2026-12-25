package io.omnitracing.observation.ai.service.diagnosis.client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * AG-UI {@code input.chat_extra} 扩展参数(对齐 Python SDK {@code ChatExtra})。
 *
 * @since M1.6 (Story 135358488 模块 F)
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ChatExtra {

    /**
     * 客户端 UUID。
     */
    private String agentClientUuid;

    /**
     * 图片 cos 地址列表。
     */
    private List<String> attachedImages;

    /**
     * 额外请求头,调用 MCP 工具时透传。
     */
    private Map<String, String> extraHeaders;

    /**
     * 背景知识。
     */
    private String backgroundKnowledge;

    /**
     * 转为 JSON payload,省略空字段(对齐 Python SDK {@code to_payload} 语义)。
     */
    public Map<String, Object> toPayload() {
        Map<String, Object> out = new java.util.HashMap<>();
        if (agentClientUuid != null && !agentClientUuid.isEmpty()) {
            out.put("agent_client_uuid", agentClientUuid);
        }
        if (attachedImages != null && !attachedImages.isEmpty()) {
            out.put("attached_images", attachedImages);
        }
        if (extraHeaders != null && !extraHeaders.isEmpty()) {
            out.put("extra_headers", extraHeaders);
        }
        if (backgroundKnowledge != null && !backgroundKnowledge.isEmpty()) {
            out.put("background_knowledge", backgroundKnowledge);
        }
        return out;
    }
}
