package io.omnitracing.observation.datacollector.web.facade.impl;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tcd.infra.dto.response.BaseRpcResponse;
import com.tcd.infra.dto.response.PageResponseDto;
import io.omnitracing.observation.datacollector.dto.PaasAppKeyDTO;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyAddReq;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyPageReq;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyUpdateReq;
import io.omnitracing.observation.datacollector.facade.PaasAppKeyFacade;
import io.omnitracing.observation.datacollector.web.model.PaasAppKeyPO;
import io.omnitracing.observation.datacollector.web.service.PaasAppKeyService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

/**
 * @create 2024/11/28 19:46
 */
@Service
@Component
@Slf4j
public class PaasAppKeyFacadeImpl implements PaasAppKeyFacade {

    @Autowired
    private PaasAppKeyService paasAppKeyService;

    @Override
    public BaseRpcResponse<PaasAppKeyDTO> add(PaasAppKeyAddReq req) {
        PaasAppKeyPO po = paasAppKeyService.insert(req);
        if (po == null) {
            return BaseRpcResponse.build(null);
        }
        return BaseRpcResponse.build(po.model2vo());
    }

    @Override
    public BaseRpcResponse<PaasAppKeyDTO> update(PaasAppKeyUpdateReq req) {
        PaasAppKeyPO po = paasAppKeyService.update(req);
        if (po == null) {
            return BaseRpcResponse.build(null);
        }
        return BaseRpcResponse.build(po.model2vo());
    }

    @Override
    public BaseRpcResponse<Boolean> delete(Long id, String operator) {
        paasAppKeyService.delete(id, operator);
        return BaseRpcResponse.build(true);
    }

    @Override
    public PageResponseDto<PaasAppKeyDTO> page(PaasAppKeyPageReq req) {
        PageResponseDto<PaasAppKeyDTO> response = new PageResponseDto<>();
        Page<PaasAppKeyPO> page = paasAppKeyService.page(req);
        if (page == null || CollectionUtils.isEmpty(page.getRecords())) {
            return response;
        }
        response.setPageNo((int) page.getCurrent());
        response.setPageSize((int) page.getSize());
        response.setContent(page.getRecords().stream().map(PaasAppKeyPO::model2vo).collect(Collectors.toList()));
        response.setTotalCount((int) page.getTotal());
        return response;
    }

}
