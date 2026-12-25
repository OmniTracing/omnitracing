package io.omnitracing.observation.datacollector.web.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyAddReq;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyPageReq;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyUpdateReq;
import io.omnitracing.observation.datacollector.web.model.PaasAppKeyPO;

/**
 * @description 针对表【hub_paas_app_key(paas应用密钥表)】的数据库操作Service
 * @createDate 2024-11-27 17:14:40
 */
public interface PaasAppKeyService extends IService<PaasAppKeyPO> {

    /**
     * 新增
     *
     * @param req
     * @return
     */
    PaasAppKeyPO insert(PaasAppKeyAddReq req);

    /**
     * 更新
     *
     * @param req
     * @return
     */
    PaasAppKeyPO update(PaasAppKeyUpdateReq req);

    /**
     * 根据主键删除
     *
     * @param id
     */
    void delete(Long id, String operator);


    /**
     *
     * @param secretId
     * @param secretKey
     * @param endpoint
     * @return
     */
    PaasAppKeyPO addOrUpdateDefaultAppKey(String secretId, String secretKey, String endpoint);


    /**
     * 根据密钥查询
     * @param secretId
     * @return
     */
    PaasAppKeyPO queryDefaultAppKey(String secretId);

    /**
     * 分页查询
     *
     * @param req
     * @return
     */
    Page<PaasAppKeyPO> page(PaasAppKeyPageReq req);
}
