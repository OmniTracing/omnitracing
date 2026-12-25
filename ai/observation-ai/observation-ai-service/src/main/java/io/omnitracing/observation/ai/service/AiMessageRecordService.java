package io.omnitracing.observation.ai.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.observation.ai.dto.chat.MessageRecordPageDTO;
import io.omnitracing.observation.ai.dto.chat.SaveMessageRequestDTO;
import io.omnitracing.observation.ai.entity.AiMessageRecord;

import java.util.List;

/**
 * @date 2026/6/30
 * @description AI对话消息记录服务
 */
public interface AiMessageRecordService extends IService<AiMessageRecord> {

    /**
     * 保存消息记录（messageId由后端自动生成）
     *
     * @param dto
     * @return
     */
    AiMessageRecord createMessage(SaveMessageRequestDTO dto);

    /**
     * 游标分页查询指定会话下的消息列表
     *
     * @param sessionId 会话ID
     * @param cursor    游标（seqNo，0 表示从头开始）
     * @param size      每页条数
     * @return 游标分页结果
     */
    MessageRecordPageDTO listBySessionId(Long sessionId, Integer cursor, Integer size);

    /**
     * 获取会话内最大消息序号
     *
     * @param sessionId 会话ID
     * @return 最大序号，无消息时返回0
     */
    Integer getMaxSeqNo(Long sessionId);

    /**
     * 获取会话内下一个消息序号
     *
     * @param sessionId
     * @return
     */
    Integer getNextSeqNo(Long sessionId);

    /**
     * 查询会话下所有消息（不分页，按seqNo升序）
     *
     * @param sessionId 会话ID
     * @return 消息列表
     */
    List<AiMessageRecord> listBySessionId(Long sessionId);

    /**
     * 根据sessionId查询最新的msgSize条消息
     *
     * @param sessionId
     * @param msgSize
     * @return
     */
    List<AiMessageRecord> listLatestMsgBySessionId(Long sessionId, Integer msgSize);

    /**
     * 查询目前最新的对话内容
     *
     * @param sessionId
     * @return
     */
    AiMessageRecord queryLastestMessage(Long sessionId);
}