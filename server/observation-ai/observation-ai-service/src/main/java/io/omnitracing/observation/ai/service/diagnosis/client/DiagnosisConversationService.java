package io.omnitracing.observation.ai.service.diagnosis.client;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.entity.DiagnosisConversationPO;
import io.omnitracing.observation.ai.facade.enums.ConversationType;
import io.omnitracing.observation.ai.mapper.DiagnosisConversationMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;

/**
 * 完整 Knot 对话持久化服务:每会话每轮一行,存储完整 AG-UI 协议事件流 JSON。
 *
 * @since M2.4
 */
@Slf4j
@Service
public class DiagnosisConversationService {

    /** MEDIUMTEXT 安全上限(MySQL MEDIUMTEXT 上限约 16MB,留余量)。 */
    private static final int MAX_CONTENT_BYTES = 15 * 1024 * 1024;

    @Resource
    private DiagnosisConversationMapper conversationMapper;

    @Resource
    private DiagnosisAppConfig diagnosisAppConfig;

    /**
     * 独立小事务保存一条完整对话记录。
     *
     * @param aiConversationId            会话 ID(本地 UUID)
     * @param fullContent          完整 AG-UI 协议对话 JSON
     * @param chatUser             对话用户
     * @param conversationType     对话类型 TEAM/PERSONAL(由调用方在 ConversationContext 中显式设置)
     * @return true=落库成功;false=失败(已日志告警,调用方忽略)
     */
    public boolean saveConversation(String fullContent,
                                    String messageId,
                                    String aiConversationId,
                                    String chatUser,
                                    ConversationType conversationType) {
        if (fullContent == null) {
            fullContent = "[]";
        }
        // 截断保护:超出 MEDIUMTEXT 安全上限时截断
        int contentSize = fullContent.length();
        if (contentSize > MAX_CONTENT_BYTES) {
            log.warn("[conversation] content too large, truncating, aiConversationId={}, originalSize={}",aiConversationId
                    , contentSize);
            fullContent = fullContent.substring(0, MAX_CONTENT_BYTES);
            contentSize = MAX_CONTENT_BYTES;
        }

        DiagnosisConversationPO po = new DiagnosisConversationPO();
        po.setMessageId(messageId);
        po.setFullContent(fullContent);
        po.setContentSize(contentSize);
        po.setCreatedBy(chatUser);
        po.setAiConversationId(aiConversationId);
        po.setConversationType(conversationType != null ? conversationType.getCode() : null);
        try {
            conversationMapper.insert(po);
            return true;
        } catch (Exception e) {
            log.error("[conversation] save failed (isolated, non-blocking), aiConversationId={}, err={}",
                    aiConversationId, e.toString());
            throw e;
        }
    }

    /**
     * 按 session + turn 查询完整对话记录。
     *
     * @return 对话记录;不存在时返回 null。
     */
    public DiagnosisConversationPO getLatestConversation(String aiConversationId) {
        LambdaQueryWrapper<DiagnosisConversationPO> qw = new LambdaQueryWrapper();
        qw.eq(DiagnosisConversationPO::getAiConversationId, aiConversationId);
        qw.orderByDesc(DiagnosisConversationPO::getId);
        qw.last("limit 1");
        return conversationMapper.selectOne(qw);
    }

    /**
     * 根据sessionId批量查询.是否有平台系统的对话内容记录
     *
     * @param aiConversationIds
     * @return
     */
    public List<DiagnosisConversationPO> listSystemRecordsInSessionIds(List<String> aiConversationIds) {
        LambdaQueryWrapper<DiagnosisConversationPO> qw = new LambdaQueryWrapper();
        qw.in(DiagnosisConversationPO::getAiConversationId, aiConversationIds);
        qw.eq(DiagnosisConversationPO::getCreatedBy, diagnosisAppConfig.getAgentTeamUser());
        return conversationMapper.selectList(qw);
    }

}
