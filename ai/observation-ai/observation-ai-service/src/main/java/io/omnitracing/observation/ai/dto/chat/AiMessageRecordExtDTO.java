package io.omnitracing.observation.ai.dto.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @date 2026/7/10
 * @description 和knot对话的扩展参数信息体
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AiMessageRecordExtDTO {

    /**
     * 对话knot的记录id
     */
    private String aiConversationId;


}
