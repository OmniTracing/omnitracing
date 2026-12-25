package io.omnitracing.observation.datacollector.web.facade.impl;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
import io.omnitracing.observation.datacollector.enums.PaasTypeEnum;
import io.omnitracing.observation.datacollector.facade.PaasInstanceFacade;
import io.omnitracing.observation.datacollector.web.model.PaasInstancePO;
import io.omnitracing.observation.datacollector.web.model.PaasInstanceTypePO;
import io.omnitracing.observation.datacollector.web.service.PaasInstanceService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @create 2024/11/28 19:57
 */
@Service
@Component
@Slf4j
public class PaasInstanceFacadeImpl implements PaasInstanceFacade {

    @Autowired
    private PaasInstanceService paasInstanceService;

    @Override
    public BaseRpcResponse<List<PaasInstanceDTO>> saveBatch(PaasInstanceAddReq req) {
        List<PaasInstancePO> poList = paasInstanceService.insert(req);
        if (CollectionUtils.isEmpty(poList)) {
            return BaseRpcResponse.build(null);
        }
        return BaseRpcResponse.build(poList.stream().map(PaasInstancePO::model2vo).collect(Collectors.toList()));
    }

    @Override
    public BaseRpcResponse<PaasInstanceDTO> update(PaasInstanceUpdateReq req) {
        PaasInstancePO po = paasInstanceService.update(req);
        if (po == null) {
            return BaseRpcResponse.build(null);
        }
        return BaseRpcResponse.build(po.model2vo());
    }

    @Override
    public BaseRpcResponse<Boolean> delete(Long id, String operator) {
        paasInstanceService.delete(id, operator);
        return BaseRpcResponse.build(true);
    }

    @Override
    public PageResponseDto<PaasInstanceDTO> page(PaasInstancePageReq req) {
        PageResponseDto<PaasInstanceDTO> response = new PageResponseDto<>();
        Page<PaasInstancePO> page = paasInstanceService.page(req);
        if (page == null || CollectionUtils.isEmpty(page.getRecords())) {
            return response;
        }

        // 返回值
        List<PaasInstanceDTO> list = page.getRecords().stream().map(PaasInstancePO::model2vo).collect(Collectors.toList());
        // 地区中文名
        List<RegionDTO> regionList = paasInstanceService.listRegion();
        Map<String, RegionDTO> map = new HashMap<>();
        if (CollectionUtils.isNotEmpty(regionList)) {
            map = regionList.stream().collect(Collectors.toMap(RegionDTO::getRegion, o -> o, (o1, o2) -> o1));
        }
        for (PaasInstanceDTO record : list) {
            RegionDTO regionDTO = map.get(record.getRegion());
            record.setRegionCname(record.getRegion());
            if (regionDTO != null) {
                record.setRegionCname(regionDTO.getName());
            }
        }
        response.setPageNo((int) page.getCurrent());
        response.setPageSize((int) page.getSize());
        response.setContent(list);
        response.setTotalCount((int) page.getTotal());
        return response;
    }

    @Override
    public BaseRpcResponse<List<PaasInstanceDTO>> listByInstanceId(String env, List<String> instanceIds) {
        if (CollectionUtils.isEmpty(instanceIds) || StringUtils.isBlank(env)) {
            return BaseRpcResponse.build(null);
        }
        List<PaasInstancePO> list = paasInstanceService.listByInstanceId(env, instanceIds);
        if (CollectionUtils.isEmpty(list)) {
            return BaseRpcResponse.build(null);
        }
        return BaseRpcResponse.build(list.stream().map(PaasInstancePO::model2vo).collect(Collectors.toList()));
    }

    @Override
    public BaseRpcResponse<List<RegionDTO>> listRegion() {
        List<RegionDTO> list = paasInstanceService.listRegion();
        return BaseRpcResponse.build(list);
    }

    @Override
    public PageResponseDto<TencentPaasInstanceDTO> queryTencentInstance(TencentInstancePageReq req) {
        PageResponseDto<TencentPaasInstanceDTO> response = new PageResponseDto<>();
        Page<TencentPaasInstanceDTO> page = paasInstanceService.queryTencentInstance(req);
        if (page == null || CollectionUtils.isEmpty(page.getRecords())) {
            return response;
        }
        List<TencentPaasInstanceDTO> records = page.getRecords();
        // 查询当前已经选择
        List<PaasInstancePO> paasInstanceList = paasInstanceService.listByGroupId(req.getGroupId(), req.getEnv());
        if (CollectionUtils.isNotEmpty(paasInstanceList)) {
            Map<String, PaasInstancePO> map = paasInstanceList.stream().collect(Collectors.toMap(PaasInstancePO::getInstanceId, o -> o, (o1, o2) -> o1));
            for (TencentPaasInstanceDTO record : records) {
                String instanceId = record.getInstanceId();
                if (map.get(instanceId) != null) {
                    // 标记已选择
                    record.setSelected(true);
                }
            }
        }
        response.setPageNo((int) page.getCurrent());
        response.setPageSize((int) page.getSize());
        response.setContent(records);
        response.setTotalCount((int) page.getTotal());
        return response;
    }

    @Override
    public BaseRpcResponse<List<PaasInstanceTypeInfoDTO>> listInstanceType(String env, Long groupId) {
        List<PaasInstanceTypeInfoDTO> list = new ArrayList<>();
        List<PaasInstanceTypePO> countList = paasInstanceService.countByType(env, groupId);
        if (countList == null) {
            countList = new ArrayList<>();
        }
        Map<String, PaasInstanceTypePO> map = countList.stream().collect(Collectors.toMap(PaasInstanceTypePO::getType, o -> o));
        for (PaasTypeEnum value : PaasTypeEnum.values()) {
            // 获取数量
            PaasInstanceTypePO typePO = map.get(value.getCode());
            Integer count = null;
            if (typePO != null) {
                count = typePO.getCnt();
            }
            // 如果为空，设置为0
            list.add(new PaasInstanceTypeInfoDTO()
                    .setType(value.getCode())
                    .setName(value.getName())
                    .setCount(count == null ? 0 : count));
        }
        return BaseRpcResponse.build(list);
    }

    @Override
    public BaseRpcResponse<List<PaasInstanceDTO>> listByInstanceIpList(String env, List<String> ips) {
        if (CollectionUtils.isEmpty(ips) || StringUtils.isBlank(env)) {
            return BaseRpcResponse.build(null);
        }
        List<PaasInstancePO> list = paasInstanceService.listByInstanceIpList(env, ips);
        if (CollectionUtils.isEmpty(list)) {
            return BaseRpcResponse.build(null);
        }
        return BaseRpcResponse.build(list.stream().map(PaasInstancePO::model2vo).collect(Collectors.toList()));
    }

    @Override
    public BaseRpcResponse<List<PaasInstanceDTO>> listByInstanceIpList(List<String> ips) {
        if (CollectionUtils.isEmpty(ips)) {
            return BaseRpcResponse.build(null);
        }
        List<PaasInstancePO> list = paasInstanceService.listByInstanceIpList(ips);
        if (CollectionUtils.isEmpty(list)) {
            return BaseRpcResponse.build(null);
        }
        return BaseRpcResponse.build(list.stream().map(PaasInstancePO::model2vo).collect(Collectors.toList()));
    }

    @Override
    public BaseRpcResponse<List<PaasInstanceDTO>> listByEnv(String env) {
        if (StringUtils.isEmpty(env)) {
            return BaseRpcResponse.build(null);
        }
        List<PaasInstancePO> list = paasInstanceService.listByEnv(env);
        if (CollectionUtils.isEmpty(list)) {
            return BaseRpcResponse.build(null);
        }
        return BaseRpcResponse.build(list.stream().map(PaasInstancePO::model2vo).collect(Collectors.toList()));
    }
}
