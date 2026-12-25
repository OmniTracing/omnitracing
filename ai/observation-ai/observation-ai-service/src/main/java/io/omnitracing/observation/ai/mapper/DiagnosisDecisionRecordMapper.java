package io.omnitracing.observation.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.observation.ai.entity.DiagnosisDecisionRecordPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 决策结果审计 Mapper。
 *
 * @since M2.2 (恢复 decision_record)
 */
@Mapper
public interface DiagnosisDecisionRecordMapper extends BaseMapper<DiagnosisDecisionRecordPO> {
}
