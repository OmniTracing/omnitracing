package io.omnitracing.observation.ai.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.observation.ai.dto.ChatFeedbackRequestDTO;
import io.omnitracing.observation.ai.entity.ChatFeedbackPO;
import io.omnitracing.observation.ai.vo.ChatFeedbackVO;

/**
 * Agent 对话反馈记录服务
 *
 * @date 2026/7/9
 */
public interface ChatFeedbackService extends IService<ChatFeedbackPO> {

    /**
     * 提交反馈（upsert 语义：同一用户对同一消息仅保留一条记录，以最新为准）
     *
     * @param dto 反馈请求 DTO
     * @return 保存后的反馈记录
     */
    ChatFeedbackPO submitFeedback(ChatFeedbackRequestDTO dto);

    /**
     * 查询单条消息的反馈统计（点赞数、点踩数、当前用户反馈状态）
     *
     * @param messageId     消息唯一 ID
     * @param feedbackUser  当前反馈用户标识（用于查当前用户反馈状态，可空）
     * @return 反馈统计 VO
     */
    ChatFeedbackVO getFeedbackByMessageId(String messageId, String feedbackUser);
}
