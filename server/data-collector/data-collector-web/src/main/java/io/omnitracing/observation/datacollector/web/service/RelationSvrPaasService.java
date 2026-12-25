package io.omnitracing.observation.datacollector.web.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.observation.datacollector.dto.req.RelationSvrPaasSaveReq;
import io.omnitracing.observation.datacollector.web.model.ServicePaasInstanceRelationPO;

import java.util.List;

/**
* @description 针对表【service_paas_instance_relation(服务跟paas实例关联表)】的数据库操作Service
* @createDate 2025-02-27 14:56:44
*/
public interface RelationSvrPaasService extends IService<ServicePaasInstanceRelationPO> {

    /**
     * 新增
     *
     * @param req
     * @return
     */
    void save(RelationSvrPaasSaveReq req);

    /**
     * 查询所有的
     *
     * @param groupId
     * @return
     */
    List<ServicePaasInstanceRelationPO> listAllByGroupId(String env, Long groupId);

    /**
     * 查询所有的
     * @param env
     * @return
     */
    List<ServicePaasInstanceRelationPO> listAll(String env);
}
