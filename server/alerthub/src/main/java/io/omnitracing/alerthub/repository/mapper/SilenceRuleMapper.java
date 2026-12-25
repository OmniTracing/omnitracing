package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.SilenceRulePO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SilenceRuleMapper extends BaseMapper<SilenceRulePO> {
}
