package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.AlertTemplatePO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * @create 2024/4/3 14:51
 * @description
 */
public interface AlertTemplateMapper extends BaseMapper<AlertTemplatePO> {

    @Select("select id,template_name,project_ids from hub_alert_template where \n" +
            "(JSON_CONTAINS(project_ids,CAST(#{projectId} AS JSON),'$') and deleted='n')\n" +
            "OR (JSON_CONTAINS(project_ids, CAST(#{commonProjectId} AS JSON), '$') and deleted='n')")
    List<AlertTemplatePO> queryTemplateByProjectId(@Param("projectId") Integer projectId,@Param("commonProjectId")Integer commonProjectId);
}
