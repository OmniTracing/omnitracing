package io.omnitracing.observation.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.observation.ai.entity.ChatFeedbackPO;

/**
 * Agent 对话反馈记录 Mapper
 *
 * @date 2026/7/9
 */
public interface ChatFeedbackMapper extends BaseMapper<ChatFeedbackPO> {

    /**
     * 原子 upsert：INSERT ON DUPLICATE KEY UPDATE。
     *
     * <p>利用唯一约束 uk_message_user (message_id, feedback_user) 保证幂等：
     * 不存在则插入，存在（含逻辑删除的旧行）则更新 feedback_type / feedback_content 并复活（is_deleted=0）。
     * 单条 SQL 原子完成，消除 RR 隔离级别下的并发读不到问题。</p>
     *
     * @param po 反馈实体（messageId / sessionId / feedbackType / feedbackContent / feedbackUser）
     * @return 1=插入成功，2=更新成功（MySQL ON DUPLICATE KEY UPDATE 约定）
     */
    int upsertFeedback(ChatFeedbackPO po);
}
