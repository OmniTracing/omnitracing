package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.GroupRulePO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface GroupRuleMapper extends BaseMapper<GroupRulePO> {

    GroupRulePO findGroupRule(@Param("groupId") long groupId);

}
