package io.omnitracing.observation.ai.vo.req;

import io.omnitracing.observation.ai.enums.ChatTypeEnum;
import lombok.Data;

import java.util.Map;

/**
 * 用户提问请求VO（面向前端，Controller层使用）
 *
 * @date 2026/7/2
 */
@Data
public class ChatRequestVO {

    /**
     * 会话ID
     */
    private Long sessionId;

    /**
     * 发送者（用户名）
     */
    private String sender;

    /**
     * 消息类型
     * @see io.omnitracing.observation.ai.enums.ChatTypeEnum
     */
    private String msgType = ChatTypeEnum.NORMAL_CHAT.getCode();

    /**
     * 用户提问内容
     */
    private String content;

    /**
     * 扩展请求参数
     */
    private ExtRequestVO ext;

    /**
     * 扩展请求参数
     */
    @Data
    public static class ExtRequestVO {

        /**
         * 故障id
         */
        private String incidentId;

        /**
         * 前端当前页面上下文（如 serviceName / namespace / traceId / incidentId / route）
         */
        private Map<String, String> pageContext;
    }


}