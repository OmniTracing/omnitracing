package io.omnitracing.observation.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.common.util.JsonUtils;
import io.omnitracing.observation.ai.dto.chat.MessageRecordPageDTO;
import io.omnitracing.observation.ai.dto.chat.SaveMessageRequestDTO;
import io.omnitracing.observation.ai.entity.AiMessageRecord;
import io.omnitracing.observation.ai.mapper.AiMessageRecordMapper;
import io.omnitracing.observation.ai.service.AiMessageRecordService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

/**
 * AI对话消息记录服务实现
 *
 * @date 2026/6/30
 */
@Service
public class AiMessageRecordServiceImpl extends ServiceImpl<AiMessageRecordMapper, AiMessageRecord> implements AiMessageRecordService {

    private static final int MAX_PAGE_SIZE = 200;

    @Override
    public AiMessageRecord createMessage(SaveMessageRequestDTO dto) {
        AssertUtils.notNull(dto, "dto不能为空");
        AssertUtils.notNull(dto.getSessionId(), "sessionId不能为空");
        AssertUtils.notNull(dto.getSenderType(), "senderType不能为空");
        AssertUtils.notNull(dto.getContent(), "content不能为空");

        int nextSeqNo = this.getNextSeqNo(dto.getSessionId());
        AiMessageRecord record = new AiMessageRecord();
        record.setSessionId(dto.getSessionId());
        record.setMessageId(IdWorker.getIdStr());
        record.setSenderType(dto.getSenderType());
        record.setSender(dto.getSender());
        record.setSeqNo(nextSeqNo);
        record.setExt(JsonUtils.toString(dto.getAiMessageRecordExtDTO()));
        record.setContent(dto.getContent());
        boolean saved = save(record);
        AssertUtils.isTrue(saved, "消息保存失败");
        return record;
    }

    @Override
    public MessageRecordPageDTO listBySessionId(Long sessionId, Integer cursor, Integer size) {
        Objects.requireNonNull(sessionId, "sessionId不能为空");
        Objects.requireNonNull(cursor, "cursor不能为空");
        Objects.requireNonNull(size, "size不能为空");

        int limit = Math.min(size, MAX_PAGE_SIZE);

        // 多查1条用于判断 hasMore
        LambdaQueryWrapper<AiMessageRecord> wrapper = new LambdaQueryWrapper<AiMessageRecord>()
                .eq(AiMessageRecord::getSessionId, sessionId)
                .eq(AiMessageRecord::getIsDeleted, 0L)
                .gt(cursor > 0, AiMessageRecord::getSeqNo, cursor)
                .orderByAsc(AiMessageRecord::getSeqNo)
                .last("LIMIT " + (limit + 1));

        List<AiMessageRecord> records = list(wrapper);

        boolean hasMore = records.size() > limit;
        if (hasMore) {
            // 去掉多余的查询结果（第 limit+1 条）
            records = records.subList(0, limit);
        }

        MessageRecordPageDTO dto = new MessageRecordPageDTO();
        dto.setList(records);
        dto.setHasMore(hasMore);
        dto.setNextCursor(records.isEmpty() ? null : records.get(records.size() - 1).getSeqNo());
        return dto;
    }

    @Override
    public Integer getMaxSeqNo(Long sessionId) {
        Objects.requireNonNull(sessionId, "sessionId不能为空");
        AiMessageRecord record = lambdaQuery()
                .eq(AiMessageRecord::getSessionId, sessionId)
                .eq(AiMessageRecord::getIsDeleted, 0L)
                .orderByDesc(AiMessageRecord::getSeqNo)
                .last("LIMIT 1")
                .one();
        return record != null ? record.getSeqNo() : 0;
    }

    @Override
    public Integer getNextSeqNo(Long sessionId) {
        return this.getBaseMapper().getNextSeqNo(sessionId);
    }

    @Override
    public List<AiMessageRecord> listBySessionId(Long sessionId) {
        AssertUtils.notNull(sessionId, "sessionId不能为空");
        return lambdaQuery()
                .eq(AiMessageRecord::getSessionId, sessionId)
                .eq(AiMessageRecord::getIsDeleted, 0L)
                .orderByAsc(AiMessageRecord::getSeqNo)
                .list();
    }

    @Override
    public List<AiMessageRecord> listLatestMsgBySessionId(Long sessionId, Integer msgSize) {
        AssertUtils.notNull(sessionId, "sessionId不能为空");
        AssertUtils.isTrue(msgSize!=null && msgSize > 0 && msgSize < 10, "查询数量必须在1-10之间");
        return lambdaQuery()
                .eq(AiMessageRecord::getSessionId, sessionId)
                .eq(AiMessageRecord::getIsDeleted, 0L)
                .orderByDesc(AiMessageRecord::getSeqNo)
                .last("limit " + msgSize + " ")
                .list();
    }

    @Override
    public AiMessageRecord queryLastestMessage(Long sessionId) {
        AssertUtils.notNull(sessionId, "sessionId不能为空");
        return lambdaQuery()
                .eq(AiMessageRecord::getSessionId, sessionId)
                .eq(AiMessageRecord::getIsDeleted, 0L)
                .orderByDesc(AiMessageRecord::getSeqNo)
                .last("LIMIT 1")
                .one();
    }
}
