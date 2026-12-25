package io.omnitracing.observation.ai.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.observation.ai.dto.chat.SessionPageDTO;
import io.omnitracing.observation.ai.entity.AiMessageRelation;

import java.util.List;

/**
 * @date 2026/6/30
 * @description AI消息关联服务
 */
public interface AiMessageRelationService extends IService<AiMessageRelation> {

    /**
     * 创建消息关联（sessionId由后端自动生成，无需前端传入）
     *
     * @param title     对话标题
     * @param createdBy 创建人
     * @return 创建的消息关联对象
     */
    AiMessageRelation createRelation(String title, String createdBy);

    /**
     * 游标分页查询会话列表（按 id 倒序）
     *
     * @param createdBy 创建人
     * @param cursor    游标（id，传 0 表示从头拉取）
     * @param size      每页条数
     * @return 游标分页结果
     */
    SessionPageDTO getSession(String createdBy, Long cursor, Integer size);

    /**
     * 根据用户名和标题关键词查询会话（用于同一用户多故障时精确匹配）
     *
     * @param createdBy    创建人
     * @param titleKeyword 标题关键词（如 incidentId）
     * @return 匹配的会话列表（按创建时间倒序）
     */
    List<AiMessageRelation> getByUsernameAndTitleLike(String createdBy, String titleKeyword);

    /**
     * 更新会话标题
     *
     * @param sessionId 会话ID
     * @param title     新标题
     * @param updatedBy 更新人
     * @return 更新后的消息关联对象
     */
    boolean updateTitle(Long sessionId, String title, String updatedBy);

    /**
     * 逻辑删除会话（根据 sessionId 找到对应 id 后删除）
     *
     * @param sessionId 会话ID
     */
    void deleteBySessionId(Long sessionId);
}