package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.SubscribeResourcePO;
import org.apache.ibatis.annotations.Mapper;

/**
 * @create 2024/4/9 14:22
 * @description 资源订阅mapper
 */
@Mapper
public interface SubscribeResourceMapper extends BaseMapper<SubscribeResourcePO> {
}
