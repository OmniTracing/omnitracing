package io.omnitracing.observation.ai.dto.decision;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @date 2026/6/9
 * @description 和knot机器人发起对话的DTO
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class KnotRobotChatDTO {

    /**
     * 业务领域id
     */
    private Integer domainId;

    /**
     * 消息内容
     */
    private String message;

    @JsonAlias("conversation_id")
    private String conversationId;

    @JsonAlias("model")
    private String model;

    @JsonAlias("stream")
    private Boolean stream;

    @JsonAlias("enable_web_search")
    private Boolean enableWebSearch;

    private String username;

    @JsonAlias("chat_extra")
    private Object chat_extra = null;

}
