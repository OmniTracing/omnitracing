package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.AlertRulePO;
import org.apache.ibatis.annotations.Mapper;

/**
 * alert_rule表对应的Mapper
 */
@Mapper
public interface AlertRuleMapper extends BaseMapper<AlertRulePO> {

}
