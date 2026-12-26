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
     * 前端控制台当前页面上下文。
     */
    private Map<String, String> pageContext;

    /**
     * 转为 JSON payload,省略空字段(对齐 Python SDK {@code to_payload} 语义)。
     */
    public Map<String, Object> toPayload() {
        Map<String, Object> out = new java.util.HashMap<>();
        putIfHasText(out, "agent_client_uuid", agentClientUuid);
        putIfNotEmpty(out, "attached_images", attachedImages);
        putIfNotEmpty(out, "extra_headers", extraHeaders);
        putIfHasText(out, "background_knowledge", backgroundKnowledge);
        putIfNotEmpty(out, "page_context", pageContext);
        return out;
    }

    private static void putIfHasText(Map<String, Object> dst, String key, String value) {
        if (value != null && !value.isEmpty()) {
            dst.put(key, value);
        }
    }

    private static void putIfNotEmpty(Map<String, Object> dst, String key, List<?> list) {
        if (list != null && !list.isEmpty()) {
            dst.put(key, list);
        }
    }

    private static void putIfNotEmpty(Map<String, Object> dst, String key, Map<?, ?> map) {
        if (map != null && !map.isEmpty()) {
            dst.put(key, map);
        }
    }
}
