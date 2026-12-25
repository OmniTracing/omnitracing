package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.common.bo.resp.HisIncidentDataRespBO;
import io.omnitracing.alerthub.repository.domain.HisAlertPO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;

@Mapper
public interface HisAlertMapper extends BaseMapper<HisAlertPO> {

    int updateRefIncidentId(@Param("gid") long gid, @Param("aid") String aid, @Param("iid") String iid);

    HisIncidentDataRespBO queryAvgAndMaxDiscoverTimeCost(@Param("bizGroupIdList") List<Long> bizGroupIdList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    /**
     * 物理删除create_at早于指定时间的历史告警数据
     */
    @Delete("DELETE FROM hub_his_alerts WHERE create_at < #{beforeTime} order by id asc LIMIT #{batchSize}")
    int deleteByCreateAtBefore(@Param("beforeTime") Date beforeTime, @Param("batchSize") int batchSize);

    /**
     * 根据create_at查询主键ID上限
     * 使用MAX(id)聚合函数，性能更优
     *
     * @param beforeTime 时间阈值
     * @return 满足条件的主键ID上限，如果没有数据则返回null
     */
    @Select("SELECT MAX(id) FROM hub_his_alerts WHERE create_at < #{beforeTime}")
    Long selectMaxIdByCreateAtBefore(@Param("beforeTime") Date beforeTime);
}
