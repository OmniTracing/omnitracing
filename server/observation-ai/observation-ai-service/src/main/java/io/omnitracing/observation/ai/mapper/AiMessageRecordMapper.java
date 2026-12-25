package io.omnitracing.observation.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.observation.ai.entity.AiMessageRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * @date 2026/6/30
 * @description AI对话消息记录表
 */
@Mapper
public interface AiMessageRecordMapper extends BaseMapper<AiMessageRecord> {

    /** 逻辑删除单条消息（is_deleted = id） */
    int logicDeleteByMessageId(@Param("messageId") String messageId);

    /** 逻辑删除整个会话的消息（is_deleted = id） */
    int logicDeleteBySessionId(@Param("sessionId") Long sessionId);

    /**
     * 获取对话记录的下一个seqId
     *
     * @param sessionId
     * @return
     */
    int getNextSeqNo(@Param("sessionId") Long sessionId);
}
