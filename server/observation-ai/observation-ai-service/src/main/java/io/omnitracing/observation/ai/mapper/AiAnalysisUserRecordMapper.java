package io.omnitracing.observation.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.observation.ai.entity.AiAnalysisUserRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户分析记录 Mapper
 *
 * @date 2026/7/1
 */
@Mapper
public interface AiAnalysisUserRecordMapper extends BaseMapper<AiAnalysisUserRecord> {

}