package io.omnitracing.observation.datacollector.web.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.observation.datacollector.web.model.PaasInstancePO;
import io.omnitracing.observation.datacollector.web.model.PaasInstanceTypePO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.ResultType;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
* @description 针对表【paas_instance(paas实例表)】的数据库操作Mapper
* @createDate 2024-11-27 17:51:51
*/
public interface PaasInstanceMapper extends BaseMapper<PaasInstancePO> {


    /**
     * 根据paas type统计实例数量
     *
     * @param groupId
     * @return
     */
    @Select({"select type, count(*) as cnt from t_paas_instance where group_id=#{groupId} and env=#{env} and deleted = 0 group by type"})
    @ResultType(PaasInstanceTypePO.class)
    List<PaasInstanceTypePO> countByType(@Param("env") String env, @Param("groupId") Long groupId);

}





