package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.common.bo.resp.HisIncidentDataRespBO;
import io.omnitracing.alerthub.common.bo.resp.HisIncidentRespondersDataRespBO;
import io.omnitracing.alerthub.repository.domain.HisIncidentPO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;

public interface HisIncidentMapper extends BaseMapper<HisIncidentPO> {

    int saveIncident(HisIncidentPO incident);

    Integer countAckTime(@Param("bizGroupIdList") List<Long> bizGroupIdList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    Integer queryAckTimeByOffset(@Param("bizGroupIdList") List<Long> bizGroupIdList, @Param("startTime") long startTime, @Param("endTime") long endTime, @Param("offset") int offset);

    Integer countCloseTime(@Param("bizGroupIdList") List<Long> bizGroupIdList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    Integer queryCloseTimeByOffset(@Param("bizGroupIdList") List<Long> bizGroupIdList, @Param("startTime") long startTime, @Param("endTime") long endTime, @Param("offset") int offset);

    Integer countRecordTime(@Param("bizGroupIdList") List<Long> bizGroupIdList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    Integer queryRecordTimeByOffset(@Param("bizGroupIdList") List<Long> bizGroupIdList, @Param("startTime") long startTime, @Param("endTime") long endTime, @Param("offset") int offset);

    HisIncidentDataRespBO queryAvgAndMaxAckTimeCost(@Param("bizGroupIdList") List<Long> bizGroupIdList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    HisIncidentDataRespBO queryAvgAndMaxCloseTimeCost(@Param("bizGroupIdList") List<Long> bizGroupIdList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    HisIncidentDataRespBO queryAvgAndMaxDiscoverTimeCost(@Param("bizGroupIdList") List<Long> bizGroupIdList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    //物理删除接口，用于数据归档
    @Delete("DELETE FROM hub_his_incidents WHERE create_at < #{beforeTime} order by id asc LIMIT #{batchSize}")
    Integer deleteByCreateAtBefore(@Param("beforeTime") Date beforeTime, @Param("batchSize") int batchSize);

    /**
     * 根据create_at查询主键ID上限
     * 使用MAX(id)聚合函数，性能更优
     *
     * @param beforeTime 时间阈值
     * @return 满足条件的主键ID上限，如果没有数据则返回null
     */
    @Select("SELECT MAX(id) FROM hub_his_incidents WHERE create_at < #{beforeTime}")
    Long selectMaxIdByCreateAtBefore(@Param("beforeTime") Date beforeTime);
}
