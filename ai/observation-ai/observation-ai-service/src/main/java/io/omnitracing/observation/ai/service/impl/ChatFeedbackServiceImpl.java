package io.omnitracing.observation.ai.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.observation.ai.dto.ChatFeedbackRequestDTO;
import io.omnitracing.observation.ai.entity.AiMessageRecord;
import io.omnitracing.observation.ai.entity.ChatFeedbackPO;
import io.omnitracing.observation.ai.enums.FeedbackTypeEnum;
import io.omnitracing.observation.ai.enums.SenderTypeEnum;
import io.omnitracing.observation.ai.mapper.ChatFeedbackMapper;
import io.omnitracing.observation.ai.service.AiMessageRecordService;
import io.omnitracing.observation.ai.service.ChatFeedbackService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import io.omnitracing.observation.ai.vo.ChatFeedbackVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;

/**
 * Agent 对话反馈记录服务实现
 *
 * @date 2026/7/9
 */
@Slf4j
@Service
public class ChatFeedbackServiceImpl extends ServiceImpl<ChatFeedbackMapper, ChatFeedbackPO>
        implements ChatFeedbackService {

    /** 反馈文本最大长度（字符） */
    private static final int MAX_FEEDBACK_CONTENT_LENGTH = 1000;

    @Resource
    private AiMessageRecordService aiMessageRecordService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChatFeedbackPO submitFeedback(ChatFeedbackRequestDTO dto) {
        // 1. 参数基础校验
        AssertUtils.notNull(dto, "dto不能为空");
        AssertUtils.notBlank(dto.getMessageId(), "messageId不能为空");
        AssertUtils.notNull(dto.getSessionId(), "sessionId不能为空");
        AssertUtils.notBlank(dto.getFeedbackType(), "feedbackType不能为空");
        AssertUtils.notBlank(dto.getFeedbackUser(), "feedbackUser不能为空");

        // 2. 校验 feedbackType 合法性（抛 BusinessException 而非 IllegalArgumentException）
        FeedbackTypeEnum feedbackType = FeedbackTypeEnum.of(dto.getFeedbackType());
        AssertUtils.notNull(feedbackType, "非法的feedbackType: " + dto.getFeedbackType());

        // 3. 校验 messageId 真实性：必须存在于 AiMessageRecord 且为 AI 回复
        AiMessageRecord messageRecord = aiMessageRecordService.lambdaQuery()
                .eq(AiMessageRecord::getMessageId, dto.getMessageId())
                .eq(AiMessageRecord::getIsDeleted, 0L)
                .one();
        AssertUtils.notNull(messageRecord, "消息不存在: " + dto.getMessageId());
        AssertUtils.isTrue(
                SenderTypeEnum.AI.getCode().equals(messageRecord.getSenderType()),
                "只能对AI回复进行反馈，当前消息类型: " + messageRecord.getSenderType());
        AssertUtils.isTrue(
                dto.getSessionId().equals(messageRecord.getSessionId()),
                "sessionId与消息不匹配");

        // 4. 反馈文本长度截断
        String feedbackContent = dto.getFeedbackContent();
        if (feedbackContent != null && feedbackContent.length() > MAX_FEEDBACK_CONTENT_LENGTH) {
            feedbackContent = feedbackContent.substring(0, MAX_FEEDBACK_CONTENT_LENGTH);
        }

        // 5. 原子 upsert（INSERT ON DUPLICATE KEY UPDATE）
        //    单条 SQL 完成 insert/update/复活逻辑删除行，消除 RR 隔离级别下的并发问题
        //    updated_at 由 DDL ON UPDATE CURRENT_TIMESTAMP 自动刷新，不手动写回
        ChatFeedbackPO po = new ChatFeedbackPO();
        po.setMessageId(dto.getMessageId());
        po.setSessionId(dto.getSessionId());
        po.setFeedbackType(dto.getFeedbackType());
        po.setFeedbackContent(feedbackContent);
        po.setFeedbackUser(dto.getFeedbackUser());
        baseMapper.upsertFeedback(po);

        log.info("[feedback] upsert ok, messageId={}, feedbackUser={}, feedbackType={}",
                dto.getMessageId(), dto.getFeedbackUser(), dto.getFeedbackType());

        // 6. 查询返回最新状态
        return lambdaQuery()
                .eq(ChatFeedbackPO::getMessageId, dto.getMessageId())
                .eq(ChatFeedbackPO::getFeedbackUser, dto.getFeedbackUser())
                .eq(ChatFeedbackPO::getIsDeleted, 0L)
                .one();
    }

    @Override
    public ChatFeedbackVO getFeedbackByMessageId(String messageId, String feedbackUser) {
        AssertUtils.notBlank(messageId, "messageId不能为空");

        // 分别查询点赞/点踩计数
        int likeCount = (int) lambdaQuery()
                .eq(ChatFeedbackPO::getMessageId, messageId)
                .eq(ChatFeedbackPO::getFeedbackType, FeedbackTypeEnum.LIKE.getCode())
                .eq(ChatFeedbackPO::getIsDeleted, 0L)
                .count();
        int dislikeCount = (int) lambdaQuery()
                .eq(ChatFeedbackPO::getMessageId, messageId)
                .eq(ChatFeedbackPO::getFeedbackType, FeedbackTypeEnum.DISLIKE.getCode())
                .eq(ChatFeedbackPO::getIsDeleted, 0L)
                .count();

        // 查询当前用户的反馈状态
        String currentUserFeedback = null;
        String currentUserFeedbackContent = null;
        if (feedbackUser != null && !feedbackUser.isEmpty()) {
            ChatFeedbackPO userFeedback = lambdaQuery()
                    .eq(ChatFeedbackPO::getMessageId, messageId)
                    .eq(ChatFeedbackPO::getFeedbackUser, feedbackUser)
                    .eq(ChatFeedbackPO::getIsDeleted, 0L)
                    .one();
            if (userFeedback != null) {
                currentUserFeedback = userFeedback.getFeedbackType();
                currentUserFeedbackContent = userFeedback.getFeedbackContent();
            }
        }

        ChatFeedbackVO vo = new ChatFeedbackVO();
        vo.setMessageId(messageId);
        vo.setLikeCount(likeCount);
        vo.setDislikeCount(dislikeCount);
        vo.setCurrentUserFeedback(currentUserFeedback);
        vo.setCurrentUserFeedbackContent(currentUserFeedbackContent);
        return vo;
    }
}
