package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.web.controller.resp.ServicePaasMappingVO;
import io.omnitracing.alerthub.client.datacollector.dto.RelationSvrPaasDTO;
import io.omnitracing.alerthub.client.datacollector.dto.SvrTopologyDTO;
import io.omnitracing.alerthub.client.datacollector.dto.req.RelationSvrPaasSaveReq;

import java.util.List;

/**
 * @create 2025/3/3 16:15
 */
public interface RelationSvrPaasService {

    /**
     * 添加应用
     *
     * @param req
     * @return
     */
    Boolean save(RelationSvrPaasSaveReq req);


    /**
     * 查询所有的服务映射关系
     *
     * @param groupId
     * @return
     */
    List<RelationSvrPaasDTO> listAllByGroupId(String env, Long groupId);

    /**
     * 查询所有的服务映射关系
     * @param env
     * @return
     */
    List<RelationSvrPaasDTO> listAll(String env);

    /**
     * 通过服务映射与实例的关系
     *
     * @param groupId
     * @return
     */
    List<ServicePaasMappingVO> listServiceMap(String env);

    /**
     * 查询所有的服务拓扑关系
     * @return
     */
    List<SvrTopologyDTO> listAllServiceTopology(String env);

}
