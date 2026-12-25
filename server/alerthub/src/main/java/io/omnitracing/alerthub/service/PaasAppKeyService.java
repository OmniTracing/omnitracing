package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.client.datacollector.dto.PageResponseDto;
import io.omnitracing.alerthub.client.datacollector.dto.PaasAppKeyDTO;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasAppKeyAddReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasAppKeyPageReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasAppKeyUpdateReq;

/**
 * @create 2024/11/28 20:39
 */
public interface PaasAppKeyService {

    /**
     * 新增
     *
     * @param req
     * @return
     */
    PaasAppKeyDTO insert(PaasAppKeyAddReq req);

    /**
     * 更新
     *
     * @param req
     * @return
     */
    PaasAppKeyDTO update(PaasAppKeyUpdateReq req);

    /**
     * 根据主键删除
     *
     * @param id
     */
    boolean delete(Long id);

    /**
     * 分页查询
     *
     * @param req
     * @return
     */
    PageResponseDto<PaasAppKeyDTO> page(PaasAppKeyPageReq req);
}
