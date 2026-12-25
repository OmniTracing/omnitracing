package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.AlertHisEventPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * alert_his_event表对应的Mapper
 */
@Mapper
public interface AlertHisEventMapper extends BaseMapper<AlertHisEventPO> {

    /**
     * 根据first_trigger_time查询主键ID上限
     * 使用MAX(id)聚合函数，性能更优
     *
     * @param thresholdTimestamp 阈值时间戳（秒）
     * @return 满足条件的主键ID上限，如果没有数据则返回null
     */
    @Select("SELECT MAX(id) FROM alert_his_event WHERE first_trigger_time < #{thresholdTimestamp}")
    Long selectMaxIdByFirstTriggerTimeBefore(@Param("thresholdTimestamp") Long thresholdTimestamp);
}
