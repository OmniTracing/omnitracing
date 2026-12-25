package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.common.bo.resp.HisIncidentRespondersCountRespBO;
import io.omnitracing.alerthub.common.bo.resp.HisIncidentRespondersDataRespBO;
import io.omnitracing.alerthub.repository.domain.HisIncidentRespondersPO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;

@Mapper
public interface HisIncidentRespondersMapper extends BaseMapper<HisIncidentRespondersPO> {

    List<HisIncidentRespondersCountRespBO> countUserIncident(@Param("responderList") List<String> responderList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    List<HisIncidentRespondersCountRespBO> countUserNotAckIncident(@Param("responderList") List<String> responderList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    List<HisIncidentRespondersCountRespBO> countResponderAck(@Param("responderList") List<String> responderList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    List<HisIncidentRespondersCountRespBO> countResponderClose(@Param("responderList") List<String> responderList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    List<HisIncidentRespondersDataRespBO> countMaxAndAvgCloseTimeCost(@Param("responderList") List<String> responderList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    List<HisIncidentRespondersDataRespBO> countMaxAndAvgAckTimeCost(@Param("responderList") List<String> responderList, @Param("startTime") long startTime, @Param("endTime") long endTime);

    Integer queryAckTimeByOffset(@Param("responderId") String responderId, @Param("offset") Integer offset, @Param("startTime") long startTime, @Param("endTime") long endTime);

    Integer queryCloseTimeByOffset(@Param("responderId") String responderId, @Param("offset") Integer offset, @Param("startTime") long startTime, @Param("endTime") long endTime);

    //物理删除接口，用于数据归档
    @Delete("DELETE FROM hub_his_incident_responders WHERE create_at < #{beforeTime} order by id asc LIMIT #{batchSize}")
    Integer deleteByCreateAtBefore(@Param("beforeTime")Date beforeTime, @Param("batchSize")Integer batchSize);

    /**
     * 根据create_at查询主键ID上限
     * 使用MAX(id)聚合函数，性能更优
     *
     * @param beforeTime 时间阈值
     * @return 满足条件的主键ID上限，如果没有数据则返回null
     */
    @Select("SELECT MAX(id) FROM hub_his_incident_responders WHERE create_at < #{beforeTime}")
    Long selectMaxIdByCreateAtBefore(@Param("beforeTime") Date beforeTime);
}
