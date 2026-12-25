package io.omnitracing.observation.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.observation.ai.entity.DiagnosisRulePO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DiagnosisRuleMapper extends BaseMapper<DiagnosisRulePO> {
}
