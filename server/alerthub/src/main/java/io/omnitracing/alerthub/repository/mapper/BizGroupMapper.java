package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.BizGroupPO;
import io.omnitracing.alerthub.repository.domain.FlappingRulePO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BizGroupMapper extends BaseMapper<BizGroupPO> {

}
