package io.omnitracing.alerthub.service.impl;

import io.omnitracing.alerthub.client.datacollector.DataCollectorClient;
import io.omnitracing.alerthub.service.PaasInstanceService;
import io.omnitracing.alerthub.service.RelationSvrPaasService;
import io.omnitracing.alerthub.service.SvrTopologyImpl;
import io.omnitracing.alerthub.web.controller.resp.ServicePaasMappingVO;
import io.omnitracing.alerthub.client.datacollector.dto.PaasInstanceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.RelationSvrPaasDTO;
import io.omnitracing.alerthub.client.datacollector.dto.SvrTopologyDTO;
import io.omnitracing.alerthub.client.datacollector.dto.req.RelationSvrPaasSaveReq;
import io.omnitracing.alerthub.client.datacollector.enums.PaasTypeEnum;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @create 2025/3/3 17:51
 */
@Service
public class RelationSvrPaasServiceImpl implements RelationSvrPaasService {

    @Autowired
    private DataCollectorClient dataCollectorClient;

    @Autowired
    private PaasInstanceService paasInstanceService;

    @Autowired
    private SvrTopologyImpl svrTopology;

    @Override
    public Boolean save(RelationSvrPaasSaveReq req) {
        return call("save", () -> dataCollectorClient.saveRelation(req));
    }

    @Override
    public List<RelationSvrPaasDTO> listAllByGroupId(String env, Long groupId) {
        return call("listAllByGroupId", () -> dataCollectorClient.listRelationByGroupId(env, groupId));
    }

    @Override
    public List<RelationSvrPaasDTO> listAll(String env) {
        return call("listAll", () -> dataCollectorClient.listRelationAll(env));
    }

    /** Translates a data-collector transport/business failure into the runtime exception callers expect. */
    private <T> T call(String op, Call<T> call) {
        try {
            return call.run();
        } catch (IOException e) {
            throw new RuntimeException("data-collector relationSvrPaas." + op + " failed", e);
        }
    }

    private interface Call<T> {
        T run() throws IOException;
    }

    @Override
    public List<ServicePaasMappingVO> listServiceMap(String env) {
        List<SvrTopologyDTO> topologyList = new ArrayList<>();
        // 先从数据库查
        List<SvrTopologyDTO> relationList = queryFromPaasSvrRelation(env);
        if (CollectionUtils.isNotEmpty(relationList)) {
            topologyList.addAll(relationList);
        }
        // 再从拓扑关系查
        List<SvrTopologyDTO> allServiceTopology = this.listAllServiceTopology(env);
        if (CollectionUtils.isNotEmpty(allServiceTopology)) {
            topologyList.addAll(allServiceTopology);
        }
        if (CollectionUtils.isEmpty(topologyList)) {
            return Collections.emptyList();
        }
        // 获取所有实例id
        // 通过env查询所有的PAAS实例信息
        List<PaasInstanceDTO> paasInstanceList = paasInstanceService.listByEnv(env);
        Map<String, PaasInstanceDTO> paasInstanceMap = new HashMap<>();
        // 所有paas实例id, 用于过滤已经基于拓扑关系、用户自定义关联应用管理的实例
        Set<String> allPaasIpSet = new HashSet<>();
        if (CollectionUtils.isNotEmpty(paasInstanceList)) {
            paasInstanceMap = paasInstanceList.stream().collect(Collectors.toMap(PaasInstanceDTO::getIp, o -> o, (o1, o2) -> o2));
            allPaasIpSet = paasInstanceList.stream().map(PaasInstanceDTO::getIp).collect(Collectors.toSet());
        }
        // 根据服务名分类
        Map<String, List<SvrTopologyDTO>> serviceNameMap = topologyList.stream().collect(Collectors.groupingBy(SvrTopologyDTO::getServiceName));
        // 返回结果
        List<ServicePaasMappingVO> mappingListVOList = new ArrayList<>();
        // 基于拓扑关系、用户自定义关联应用，填充应用所对应的PAAS实例
        this.instanceAssociateService(serviceNameMap, mappingListVOList, paasInstanceMap, allPaasIpSet);
        // 根据服务名排序
        mappingListVOList.sort(Comparator.comparing(ServicePaasMappingVO::getService));
        // 处理没有到关联到应用的实例,放到最后
        this.dealEmptyAssociation(allPaasIpSet, mappingListVOList, paasInstanceMap);
        return mappingListVOList;
    }

    @Override
    public List<SvrTopologyDTO> listAllServiceTopology(String env) {
        return svrTopology.listAllServiceTopology(env);
    }

    private List<SvrTopologyDTO> queryFromPaasSvrRelation(String env) {
        List<SvrTopologyDTO> topologyList = new ArrayList<>();
        List<RelationSvrPaasDTO> list = this.listAll(env);
        if (CollectionUtils.isEmpty(list)) {
            return null;
        }
        // 获取所有实例id
        Set<String> allInstanceIds = list.stream().map(RelationSvrPaasDTO::getInstanceId).collect(Collectors.toSet());
        // 获取所有实例信息
        List<PaasInstanceDTO> instanceList = paasInstanceService.listByInstanceId(env, new ArrayList<>(allInstanceIds));
        if (CollectionUtils.isEmpty(instanceList)) {
            return null;
        }
        Map<String, PaasInstanceDTO> map = instanceList.stream().collect(Collectors.toMap(PaasInstanceDTO::getInstanceId, o -> o, (v1, v2) -> v1));
        for (RelationSvrPaasDTO relationSvrPaasDTO : list) {
            PaasInstanceDTO paasInstanceDTO = map.get(relationSvrPaasDTO.getInstanceId());
            if (paasInstanceDTO == null) {
                continue;
            }
            topologyList.add(new SvrTopologyDTO()
                    .setServiceName(relationSvrPaasDTO.getServiceName())
                    .setIp(paasInstanceDTO.getIp())
                    .setPort(paasInstanceDTO.getPort())
                    .setType(paasInstanceDTO.getType())
            );
        }
        return topologyList;
    }

    /**
     * 实例关联到服务
     * @param serviceNameMap
     * @param mappingListVOList
     * @param paasInstanceMap
     * @param allPaasIpSet
     */
    private void instanceAssociateService(Map<String, List<SvrTopologyDTO>> serviceNameMap, List<ServicePaasMappingVO> mappingListVOList, Map<String, PaasInstanceDTO> paasInstanceMap, Set<String> allPaasIpSet) {
        for (Map.Entry<String, List<SvrTopologyDTO>> entry : serviceNameMap.entrySet()) {
            List<SvrTopologyDTO> values = entry.getValue();
            if (CollectionUtils.isEmpty(values)) {
                continue;
            }
            // paas类型对应的实例id列表
            List<ServicePaasMappingVO.PaasInstanceMappingVO> paasMap = new ArrayList<>();
            // 返回值
            mappingListVOList.add(new ServicePaasMappingVO()
                    .setService(entry.getKey())
                    .setPaasMap(paasMap));
            // 当前服务下关联的所有实例id
            List<String> serviceInstanceIps = values.stream().map(SvrTopologyDTO::getIp).collect(Collectors.toList());
            Map<String, List<PaasInstanceDTO>> serviceInstanceMap = serviceInstanceIps.stream().map(paasInstanceMap::get).filter(Objects::nonNull).collect(Collectors.groupingBy(PaasInstanceDTO::getType));
            // 没有的类型给默认值
            for (PaasTypeEnum value : PaasTypeEnum.values()) {
                if (CollectionUtils.isEmpty(serviceInstanceMap.get(value.getCode()))) {
                    serviceInstanceMap.put(value.getCode(), new ArrayList<>());
                }
            }
            for (Map.Entry<String, List<PaasInstanceDTO>> listEntry : serviceInstanceMap.entrySet()) {
                String type = listEntry.getKey();
                PaasTypeEnum typeEnum = PaasTypeEnum.getByCode(type);
                List<PaasInstanceDTO> value = listEntry.getValue();
                Set<ServicePaasMappingVO.PaasInstanceInfo> paasInstanceInfos = new HashSet<>();
                // 返回值
                paasMap.add(new ServicePaasMappingVO.PaasInstanceMappingVO()
                        .setType(type)
                        .setName(typeEnum != null ? typeEnum.getName() : null)
                        .setInstanceIdList(paasInstanceInfos));
                if (CollectionUtils.isEmpty(value)) {
                    continue;
                }
                for (PaasInstanceDTO paasInstanceDTO : value) {
                    // 移除已经基于拓扑关系、用户自定义关联应用管理的实例
                    allPaasIpSet.remove(paasInstanceDTO.getIp());
                    ServicePaasMappingVO.PaasInstanceInfo info = new ServicePaasMappingVO.PaasInstanceInfo();
                    BeanUtils.copyProperties(paasInstanceDTO, info);
                    info.setTencentCloudUrl(typeEnum != null ? typeEnum.getCloudUrl() : null);
                    paasInstanceInfos.add(info);
                }
            }
        }
    }

    /**
     * 处理没有到关联到应用的实例
     * @param allPaasIpSet
     * @param mappingListVOList
     * @param paasInstanceMap
     */
    private void dealEmptyAssociation(Set<String> allPaasIpSet, List<ServicePaasMappingVO> mappingListVOList, Map<String, PaasInstanceDTO> paasInstanceMap) {
        // 没有关联到应用的实例，默认关联到"-"下面
        if (CollectionUtils.isEmpty(allPaasIpSet)) {
            return;
        }
        // paas类型对应的实例id列表
        List<ServicePaasMappingVO.PaasInstanceMappingVO> paasMap = new ArrayList<>();
        mappingListVOList.add(new ServicePaasMappingVO()
                .setService("-")
                .setPaasMap(paasMap));
        Map<String, List<PaasInstanceDTO>> map = allPaasIpSet.stream().map(paasInstanceMap::get).filter(Objects::nonNull).collect(Collectors.groupingBy(PaasInstanceDTO::getType));
        for (Map.Entry<String, List<PaasInstanceDTO>> entry : map.entrySet()) {
            PaasTypeEnum typeEnum = PaasTypeEnum.getByCode(entry.getKey());
            Set<ServicePaasMappingVO.PaasInstanceInfo> paasInstanceInfos = new HashSet<>();
            for (PaasInstanceDTO paasInstanceDTO : entry.getValue()) {
                ServicePaasMappingVO.PaasInstanceInfo info = new ServicePaasMappingVO.PaasInstanceInfo();
                BeanUtils.copyProperties(paasInstanceDTO, info);
                info.setTencentCloudUrl(typeEnum != null ? typeEnum.getCloudUrl() : null);
                paasInstanceInfos.add(info);
            }
            paasMap.add(new ServicePaasMappingVO.PaasInstanceMappingVO()
                    .setType(entry.getKey())
                    .setName(typeEnum != null ? typeEnum.getName() : null)
                    .setInstanceIdList(paasInstanceInfos));
        }
    }

}
