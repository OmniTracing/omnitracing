package io.omnitracing.observation.datacollector.web.facade.impl;

import org.springframework.stereotype.Service;

import com.tcd.infra.dto.response.BaseRpcResponse;
import io.omnitracing.observation.datacollector.dto.RelationSvrPaasDTO;
import io.omnitracing.observation.datacollector.dto.req.RelationSvrPaasSaveReq;
import io.omnitracing.observation.datacollector.facade.RelationSvrPaasFacade;
import io.omnitracing.observation.datacollector.web.model.ServicePaasInstanceRelationPO;
import io.omnitracing.observation.datacollector.web.service.RelationSvrPaasService;
import io.omnitracing.observation.datacollector.web.util.AssertUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @create 2025/2/28 14:16
 */
@Service
@Component
@Slf4j
public class RelationSvrPaasFacadeImpl implements RelationSvrPaasFacade {

    @Autowired
    private RelationSvrPaasService relationSvrPaasService;

    @Override
    public BaseRpcResponse<Boolean> save(RelationSvrPaasSaveReq req) {
        AssertUtils.isNotNull(req, "请求参数不能为空");
        relationSvrPaasService.save(req);
        return BaseRpcResponse.build(true);
    }

    @Override
    public BaseRpcResponse<List<RelationSvrPaasDTO>> listAllByGroupId(String env, Long groupId) {
        List<ServicePaasInstanceRelationPO> list = relationSvrPaasService.listAllByGroupId(env, groupId);
        if (CollectionUtils.isEmpty(list)) {
            return BaseRpcResponse.build(new ArrayList<>());
        }
        return BaseRpcResponse.build(list.stream().map(ServicePaasInstanceRelationPO::model2vo).collect(Collectors.toList()));
    }

    @Override
    public BaseRpcResponse<List<RelationSvrPaasDTO>> listAll(String env) {
        if (StringUtils.isBlank(env)) {
            return BaseRpcResponse.build(new ArrayList<>());
        }
        List<ServicePaasInstanceRelationPO> list = relationSvrPaasService.listAll(env);
        if (CollectionUtils.isEmpty(list)) {
            return BaseRpcResponse.build(new ArrayList<>());
        }
        return BaseRpcResponse.build(list.stream().map(ServicePaasInstanceRelationPO::model2vo).collect(Collectors.toList()));    }

//    @Override
//    public BaseRpcResponse<List<ServicePaasInstanceRelationDTO>> listByInstance(Long groupId, String instanceId) {
//        List<ServicePaasInstanceRelationPO> list = servicePaasInstanceRelationService.listByInstance(groupId, instanceId);
//        if (CollectionUtils.isEmpty(list)) {
//            return BaseRpcResponse.build(new ArrayList<>());
//        }
//        return BaseRpcResponse.build(list.stream().map(ServicePaasInstanceRelationPO::model2vo).collect(Collectors.toList()));
//    }
}
