package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.AlertTemplateBizGroupPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * @create 2024/3/21 15:27
 * @description 告警模版业务组关联mapper
 */
@Mapper
public interface AlertTemplateBizGroupMapper extends BaseMapper<AlertTemplateBizGroupPO> {
}
