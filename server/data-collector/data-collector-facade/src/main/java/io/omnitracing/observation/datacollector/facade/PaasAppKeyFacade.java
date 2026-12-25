package io.omnitracing.observation.datacollector.facade;

import com.tcd.infra.dto.response.BaseRpcResponse;
import com.tcd.infra.dto.response.PageResponseDto;
import io.omnitracing.observation.datacollector.dto.PaasAppKeyDTO;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyAddReq;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyPageReq;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyUpdateReq;

/**
 * @create 2024/11/28 19:36
 */
public interface PaasAppKeyFacade {

    /**
     * 添加应用密钥
     *
     * @param req
     * @return
     */
    BaseRpcResponse<PaasAppKeyDTO> add(PaasAppKeyAddReq req);

    /**
     * 修改应用密钥
     * @param req
     * @return
     */
    BaseRpcResponse<PaasAppKeyDTO> update(PaasAppKeyUpdateReq req);

    /**
     * 删除应用密钥
     * @param id
     * @return
     */
    BaseRpcResponse<Boolean> delete(Long id, String operator);


    /**
     * 查询应用密钥列表
     * @param req
     * @return
     */
    PageResponseDto<PaasAppKeyDTO> page(PaasAppKeyPageReq req);
}
