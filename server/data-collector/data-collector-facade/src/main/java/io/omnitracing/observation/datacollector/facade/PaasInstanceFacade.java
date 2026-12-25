package io.omnitracing.observation.datacollector.facade;

import com.tcd.infra.dto.response.BaseRpcResponse;
import com.tcd.infra.dto.response.PageResponseDto;
import io.omnitracing.observation.datacollector.dto.PaasInstanceDTO;
import io.omnitracing.observation.datacollector.dto.PaasInstanceTypeInfoDTO;
import io.omnitracing.observation.datacollector.dto.RegionDTO;
import io.omnitracing.observation.datacollector.dto.TencentPaasInstanceDTO;
import io.omnitracing.observation.datacollector.dto.req.PaasInstanceAddReq;
import io.omnitracing.observation.datacollector.dto.req.PaasInstancePageReq;
import io.omnitracing.observation.datacollector.dto.req.PaasInstanceUpdateReq;
import io.omnitracing.observation.datacollector.dto.req.TencentInstancePageReq;

import java.util.List;

/**
 * @create 2024/11/28 19:33
 */
public interface PaasInstanceFacade {

    /**
     * 添加应用
     *
     * @param req
     * @return
     */
    BaseRpcResponse<List<PaasInstanceDTO>> saveBatch(PaasInstanceAddReq req);

    /**
     * 修改应用
     *
     * @param req
     * @return
     */
    BaseRpcResponse<PaasInstanceDTO> update(PaasInstanceUpdateReq req);

    /**
     * 删除应用
     *
     * @param id
     * @return
     */
    BaseRpcResponse<Boolean> delete(Long id, String operator);

    /**
     * 查询应用列表
     *
     * @param req
     * @return
     */
    PageResponseDto<PaasInstanceDTO> page(PaasInstancePageReq req);


    /**
     * 根据实例id查询实例列表
     * @param instanceIds
     * @return
     */
    BaseRpcResponse<List<PaasInstanceDTO>> listByInstanceId(String env, List<String> instanceIds);

    /**
     * 查询区域列表
     *
     * @return
     */
    BaseRpcResponse<List<RegionDTO>> listRegion();

    /**
     * 查询腾讯云应用列表
     *
     * @param req
     * @return
     */
    PageResponseDto<TencentPaasInstanceDTO> queryTencentInstance(TencentInstancePageReq req);


    /**
     * 获取所有的实例类型信息
     *
     * @param env
     * @param groupId
     * @return
     */
    BaseRpcResponse<List<PaasInstanceTypeInfoDTO>> listInstanceType(String env, Long groupId);

    /**
     * 根据ip查询实例列表
     * @param env
     * @param ips
     * @return
     */
    BaseRpcResponse<List<PaasInstanceDTO>> listByInstanceIpList(String env, List<String> ips);


    /**
     * 根据ip查询实例列表
     *
     * @param ips
     * @return
     */
    BaseRpcResponse<List<PaasInstanceDTO>> listByInstanceIpList(List<String> ips);

    /**
     * 根据环境查询所有实例
     * @param env
     * @return
     */
    BaseRpcResponse<List<PaasInstanceDTO>> listByEnv(String env);

}
