package io.omnitracing.observation.datacollector.facade;

import com.tcd.infra.dto.response.BaseRpcResponse;
import io.omnitracing.observation.datacollector.dto.RelationSvrPaasDTO;
import io.omnitracing.observation.datacollector.dto.req.RelationSvrPaasSaveReq;

import java.util.List;

/**
 * @create 2025/2/27 20:41
 */
public interface RelationSvrPaasFacade {

    /**
     * 添加应用
     *
     * @param req
     * @return
     */
    BaseRpcResponse<Boolean> save(RelationSvrPaasSaveReq req);


    /**
     * 查询所有的
     *
     * @param groupId
     * @return
     */
    BaseRpcResponse<List<RelationSvrPaasDTO>> listAllByGroupId(String env, Long groupId);

    /**
     * 查询所有的
     * @param env
     * @return
     */
    BaseRpcResponse<List<RelationSvrPaasDTO>> listAll(String env);

}
