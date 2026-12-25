package io.omnitracing.alerthub.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.alerthub.repository.domain.AlertDatasourcePO;
import io.omnitracing.alerthub.web.controller.resp.IntegrationDatasourceVO;

import java.util.List;

/**
* @description 针对表【hub_alert_datasource(告警集成类型)】的数据库操作Service
* @createDate 2024-03-14 19:48:12
*/
public interface AlertDatasourceService extends IService<AlertDatasourcePO> {

    /**
     * 查询所有
     * @return
     */
    List<AlertDatasourcePO> listAll();

    /**
     * 通过类型查询
     * @param type
     * @return
     */
    AlertDatasourcePO getByType(String type);

    /**
     * 新增
     * @param vo
     * @return
     */
    AlertDatasourcePO insert(IntegrationDatasourceVO vo);

    /**
     * 更新
     * @param vo
     * @return
     */
    void update(IntegrationDatasourceVO vo);

    /**
     * 删除
     * @param id
     */
    void delete(Long id);

}
