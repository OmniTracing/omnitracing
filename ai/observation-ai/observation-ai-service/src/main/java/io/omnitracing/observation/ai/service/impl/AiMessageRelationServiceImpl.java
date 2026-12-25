package io.omnitracing.observation.ai.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.observation.ai.dto.chat.SessionPageDTO;
import io.omnitracing.observation.ai.entity.AiMessageRelation;
import io.omnitracing.observation.ai.mapper.AiMessageRelationMapper;
import io.omnitracing.observation.ai.service.AiMessageRelationService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * @date 2026/6/30
 * @description AI消息关联服务实现
 */
@Service
public class AiMessageRelationServiceImpl extends ServiceImpl<AiMessageRelationMapper, AiMessageRelation> implements AiMessageRelationService {

    private static final int MAX_PAGE_SIZE = 200;

    /**
     * 创建消息关联（sessionId由后端自动生成，无需前端传入）
     *
     * @param title     对话标题
     * @param createdBy 创建人
     * @return 创建的消息关联对象
     */
    @Override
    public AiMessageRelation createRelation(String title, String createdBy) {
        Objects.requireNonNull(title, "title不能为空");
        Objects.requireNonNull(createdBy, "createdBy不能为空");
        AiMessageRelation relation = new AiMessageRelation();
        relation.setSessionId((long) ThreadLocalRandom.current().nextInt(100000, 1000000));
        relation.setTitle(title);
        relation.setCreatedBy(createdBy);
        relation.setUpdatedBy(createdBy);
        save(relation);
        return relation;
    }

    /**
     * 游标分页查询会话列表（按 id 倒序）
     *
     * @param createdBy 创建人
     * @param cursor    游标（id，传 0 表示从头拉取）
     * @param size      每页条数
     * @return 游标分页结果
     */
    @Override
    public SessionPageDTO getSession(String createdBy, Long cursor, Integer size) {
        Objects.requireNonNull(createdBy, "createdBy不能为空");
        Objects.requireNonNull(cursor, "cursor不能为空");
        Objects.requireNonNull(size, "size不能为空");

        int limit = Math.min(size, MAX_PAGE_SIZE);

        // 多查1条用于判断 hasMore
        List<AiMessageRelation> records = lambdaQuery()
                .eq(AiMessageRelation::getCreatedBy, createdBy)
                .eq(AiMessageRelation::getIsDeleted, 0L)
                .lt(cursor > 0, AiMessageRelation::getId, cursor)
                .orderByDesc(AiMessageRelation::getId)
                .last("LIMIT " + (limit + 1))
                .list();

        boolean hasMore = records.size() > limit;
        if (hasMore) {
            records = records.subList(0, limit);
        }

        SessionPageDTO dto = new SessionPageDTO();
        dto.setList(records);
        dto.setHasMore(hasMore);
        dto.setNextCursor(records.isEmpty() ? null : records.get(records.size() - 1).getId());
        return dto;
    }

    /**
     * 根据用户名和标题关键词查询会话（用于同一用户多故障时精确匹配）
     *
     * @param createdBy    创建人
     * @param titleKeyword 标题关键词（如 incidentId）
     * @return 匹配的会话列表（按创建时间倒序）
     */
    @Override
    public List<AiMessageRelation> getByUsernameAndTitleLike(String createdBy, String titleKeyword) {
        Objects.requireNonNull(createdBy, "createdBy不能为空");
        Objects.requireNonNull(titleKeyword, "titleKeyword不能为空");
        return lambdaQuery()
                .eq(AiMessageRelation::getCreatedBy, createdBy)
                .like(AiMessageRelation::getTitle, titleKeyword)
                .eq(AiMessageRelation::getIsDeleted, 0L)
                .orderByDesc(AiMessageRelation::getCreatedAt)
                .list();
    }

    /**
     * 更新会话标题
     *
     * @param sessionId 会话ID
     * @param title     新标题
     * @param updatedBy 更新人
     * @return 更新后的消息关联对象
     */
    @Override
    public boolean updateTitle(Long sessionId, String title, String updatedBy) {
        Objects.requireNonNull(sessionId, "sessionId不能为空");
        Objects.requireNonNull(title, "title不能为空");
        Objects.requireNonNull(updatedBy, "updatedBy不能为空");
        return lambdaUpdate()
                .eq(AiMessageRelation::getSessionId, sessionId)
                .set(AiMessageRelation::getTitle, title)
                .set(AiMessageRelation::getUpdatedBy, updatedBy)
                .update();
    }

    /**
     * 逻辑删除会话：根据 sessionId 找到对应 id，再用 id 逻辑删除
     *
     * @param sessionId 会话ID
     */
    @Override
    public void deleteBySessionId(Long sessionId) {
        Objects.requireNonNull(sessionId, "sessionId不能为空");
        AiMessageRelation relation = lambdaQuery()
                .eq(AiMessageRelation::getSessionId, sessionId)
                .eq(AiMessageRelation::getIsDeleted, 0L)
                .one();
        if (relation == null) {
            throw new RuntimeException("会话不存在或已删除");
        }
        baseMapper.logicDeleteById(relation.getId());
    }
}