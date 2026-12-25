package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Date;

/**
* @description 针对表【hub_operate_audit(操作记录表)】的数据库操作Mapper
* @createDate 2023-12-21 20:09:40
* @Entity generator.domain.HubOperateAudit
*/
public interface HubOperateAuditMapper extends BaseMapper<HubOperateAuditPO> {

    //删除指定时间之前的数据
    // 注意：数据量大时此方式可能性能较差，建议使用 deleteByIdBefore 方法
    @Delete("DELETE FROM hub_operate_audit WHERE create_at < #{beforeTime} order by id asc LIMIT #{batchSize}")
    Integer deleteByCreateAtBefore(@Param("beforeTime") Date beforeTime, @Param("batchSize") int batchSize);

    /**
     * 根据create_at查询主键ID上限
     * 用于优化大表删除性能：先查主键范围，再根据主键删除（利用主键索引）
     *
     * @param beforeTime 时间阈值
     * @return 满足条件的主键ID上限，如果没有数据则返回null
     */
    @Select("SELECT MAX(id) FROM hub_operate_audit WHERE create_at < #{beforeTime}")
    Long selectMaxIdByCreateAtBefore(@Param("beforeTime") Date beforeTime);

    /**
     * 根据主键ID范围删除数据（利用主键索引，性能更优）
     *
     * @param maxId 删除ID小于此值的数据
     * @param batchSize 每批删除的行数
     * @return 删除的行数
     */
    @Delete("DELETE FROM hub_operate_audit WHERE id < #{maxId} ORDER BY id ASC LIMIT #{batchSize}")
    int deleteByIdBefore(@Param("maxId") Long maxId, @Param("batchSize") int batchSize);

}