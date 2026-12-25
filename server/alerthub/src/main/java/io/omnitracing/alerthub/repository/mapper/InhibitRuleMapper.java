package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.InhibitRulePO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface InhibitRuleMapper extends BaseMapper<InhibitRulePO> {
}
