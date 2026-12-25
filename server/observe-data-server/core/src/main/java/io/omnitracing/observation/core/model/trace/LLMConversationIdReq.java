package io.omnitracing.observation.core.model.trace;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for POST /v1/api_server/trace/query_llm_conversation_ids.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LLMConversationIdReq {
    private String cursor;
    private long endTime;
    private long startTime;
    private int limit;
    private String namespace;
    private String serviceName;
}
