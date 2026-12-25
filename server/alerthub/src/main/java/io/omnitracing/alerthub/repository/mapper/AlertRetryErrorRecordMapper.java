package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.AlertRetryErrorRecordPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * @create 2024/12/5 10:49
 * @description 告警重试异常记录mapper
 */
@Mapper
public interface AlertRetryErrorRecordMapper extends BaseMapper<AlertRetryErrorRecordPO> {
}
