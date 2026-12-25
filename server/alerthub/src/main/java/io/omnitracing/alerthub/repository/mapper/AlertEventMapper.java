package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.AlertEventPO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.ResultType;
import org.apache.ibatis.annotations.Select;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * @create 2023/12/18 17:02
 */
public interface AlertEventMapper extends BaseMapper<AlertEventPO> {


    @Select({"select * from ( select title,count(1) cnt from hub_his_alert_events where group_id = ${groupId} and create_at > from_unixtime(${startTime}) and create_at < from_unixtime(${endTime}) group by title ) t order by cnt desc limit ${topK} "})
    @ResultType(Map.class)
    List<Map<String, Integer>> selectTopK(@Param("startTime") Long startTime, @Param("endTime") Long endTime, @Param("groupId") Integer groupId, @Param("topK") Integer topK);

    /**
     * 根据create_at查询主键ID上限
     * 用于优化大表删除性能：先查主键范围，再根据主键删除（利用主键索引）
     *
     * @param beforeTime 时间阈值
     * @return 满足条件的主键ID上限，如果没有数据则返回null
     */
    @Select("SELECT MAX(id) FROM hub_his_alert_events WHERE create_at < #{beforeTime}")
    Long selectMaxIdByCreateAtBefore(@Param("beforeTime") Date beforeTime);

    /**
     * 根据主键ID范围删除数据（利用主键索引，性能更优）
     *
     * @param maxId 删除ID小于此值的数据
     * @param batchSize 每批删除的行数
     * @return 删除的行数
     */
    @Delete("DELETE FROM hub_his_alert_events WHERE id < #{maxId} ORDER BY id ASC LIMIT #{batchSize}")
    int deleteByIdBefore(@Param("maxId") Long maxId, @Param("batchSize") int batchSize);

}
