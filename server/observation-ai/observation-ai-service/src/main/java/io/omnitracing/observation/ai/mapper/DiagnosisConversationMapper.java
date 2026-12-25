package io.omnitracing.observation.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.observation.ai.entity.DiagnosisConversationPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 完整 Knot 对话记录 Mapper。
 *
 * @since M2.4
 */
@Mapper
public interface DiagnosisConversationMapper extends BaseMapper<DiagnosisConversationPO> {
}
