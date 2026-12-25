package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.SilenceRulePeriodPO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SilenceRulePeriodMapper extends BaseMapper<SilenceRulePeriodPO> {
}
