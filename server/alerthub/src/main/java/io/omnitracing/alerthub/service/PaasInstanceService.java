package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.client.datacollector.dto.PageResponseDto;
import io.omnitracing.alerthub.web.controller.resp.PaasInstanceVO;
import io.omnitracing.alerthub.client.datacollector.dto.PaasInstanceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.PaasInstanceTypeInfoDTO;
import io.omnitracing.alerthub.client.datacollector.dto.RegionDTO;
import io.omnitracing.alerthub.client.datacollector.dto.TencentPaasInstanceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstanceAddReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstancePageReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstanceUpdateReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.TencentInstancePageReq;

import java.util.List;

/**
 * @create 2024/11/28 20:44
 */
public interface PaasInstanceService {

    /**
     * 新增
     *
     * @param req
     * @return
     */
    List<PaasInstanceDTO> saveBatch(PaasInstanceAddReq req);

    /**
     * 更新
     *
     * @param req
     * @return
     */
    PaasInstanceDTO update(PaasInstanceUpdateReq req);

    /**
     * 逻辑删除
     *
     * @param id
     */
    boolean delete(Long id);


    /**
     * 分页查询列表
     *
     * @param req
     * @return
     */
    PageResponseDto<PaasInstanceVO> page(PaasInstancePageReq req);

    /**
     * 根据实例id查询
     *
     * @param instanceIds
     * @return
     */
    List<PaasInstanceDTO> listByInstanceId(String env, List<String> instanceIds);

    /**
     * 获取所有的region
     *
     * @return
     */
    List<RegionDTO> listRegion();

    /**
     * 查询腾讯云列表
     *
     * @param req
     * @return
     */
    PageResponseDto<TencentPaasInstanceDTO> queryTencentInstance(TencentInstancePageReq req);

    /**
     * 获取所有的实例类型信息
     *
     * @param groupId
     * @return
     */
    List<PaasInstanceTypeInfoDTO> listInstanceType(String env, Long groupId);

    /**
     * 根据ip查询实例列表
     *
     * @param env
     * @param ips
     * @return
     */
    List<PaasInstanceDTO> listByInstanceIpList(String env, List<String> ips);

    /**
     * 根据ip和端口查询实例
     *
     * @param env
     * @param ip
     * @return
     */
    PaasInstanceDTO getByIpAndPort(String env, String ip, Integer port);

    /**
     * 根据环境查询所有实例
     * @param env
     * @return
     */
     List<PaasInstanceDTO> listByEnv(String env);
}
