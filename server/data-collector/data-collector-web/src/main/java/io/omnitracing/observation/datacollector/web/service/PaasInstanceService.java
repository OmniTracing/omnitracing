package io.omnitracing.observation.datacollector.web.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.observation.datacollector.dto.RegionDTO;
import io.omnitracing.observation.datacollector.dto.TencentPaasInstanceDTO;
import io.omnitracing.observation.datacollector.dto.req.PaasInstanceAddReq;
import io.omnitracing.observation.datacollector.dto.req.PaasInstancePageReq;
import io.omnitracing.observation.datacollector.dto.req.PaasInstanceSaveOrUpdateReq;
import io.omnitracing.observation.datacollector.dto.req.PaasInstanceUpdateReq;
import io.omnitracing.observation.datacollector.dto.req.TencentInstancePageReq;
import io.omnitracing.observation.datacollector.web.model.PaasInstancePO;
import io.omnitracing.observation.datacollector.web.model.PaasInstanceTypePO;

import java.util.List;

/**
 * @description 针对表【hub_paas_instance(paas实例表)】的数据库操作Service
 * @createDate 2024-11-27 17:51:51
 */
public interface PaasInstanceService extends IService<PaasInstancePO> {

    /**
     * 新增
     *
     * @param req
     * @return
     */
    List<PaasInstancePO> insert(PaasInstanceAddReq req);

    /**
     * 更新
     *
     * @param req
     * @return
     */
    PaasInstancePO update(PaasInstanceUpdateReq req);

    /**
     * 逻辑删除
     *
     * @param id
     */
    void delete(Long id, String operator);

    /**
     * 新增或更新
     * @param req
     * @return
     */
    boolean saveOrUpdate(PaasInstanceSaveOrUpdateReq req);

    /**
     * 查询列表
     *
     * @return
     */
    List<PaasInstancePO> listAll();

    /**
     * 分页查询列表
     *
     * @param req
     * @return
     */
    Page<PaasInstancePO> page(PaasInstancePageReq req);

    /**
     * 获取所有的region
     *
     * @return
     */
    List<RegionDTO> listRegion();

    /**
     * 获取腾讯云的paas实例
     *
     * @param req
     * @return
     */
    Page<TencentPaasInstanceDTO> queryTencentInstance(TencentInstancePageReq req);

    /**
     * 根据instanceId获取paas实例
     *
     * @param env
     * @param instanceIds
     * @return
     */
    List<PaasInstancePO> listByInstanceId(String env, List<String> instanceIds);

    /**
     * 根据paas类型统计数量
     * @return
     */
    List<PaasInstanceTypePO> countByType(String env, Long groupId);

    /**
     * 根据ip获取paas实例
     * @param env
     * @param ips
     * @return
     */
    List<PaasInstancePO> listByInstanceIpList(String env, List<String> ips);

    /**
     * 根据ip获取paas实例
     *
     * @param ips
     * @return
     */
    List<PaasInstancePO> listByInstanceIpList(List<String> ips);


    /**
     * 查询列表
     *
     * @return
     */
    List<PaasInstancePO> listByGroupId(Long groupId, String env);

    /**
     * 通过环境查询所有实例
     * @param env
     * @return
     */
    List<PaasInstancePO> listByEnv( String env);

}
