package io.omnitracing.observation.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.observation.ai.entity.AiMessageRelation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * @date 2026/6/30
 * @description
 */
@Mapper
public interface AiMessageRelationMapper extends BaseMapper<AiMessageRelation> {

    /** 逻辑删除会话（is_deleted = id） */
    int logicDeleteById(@Param("id") Long id);
}
