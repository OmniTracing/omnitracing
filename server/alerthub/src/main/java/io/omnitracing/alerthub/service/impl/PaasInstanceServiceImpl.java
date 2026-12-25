package io.omnitracing.alerthub.service.impl;

import io.omnitracing.alerthub.client.datacollector.dto.PageResponseDto;
import io.omnitracing.alerthub.service.PaasInstanceService;
import io.omnitracing.alerthub.service.RelationSvrPaasService;
import io.omnitracing.alerthub.service.SvrTopologyImpl;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.resp.PaasInstanceVO;
import io.omnitracing.alerthub.client.datacollector.DataCollectorClient;
import io.omnitracing.alerthub.client.datacollector.dto.PaasInstanceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.PaasInstanceTypeInfoDTO;
import io.omnitracing.alerthub.client.datacollector.dto.RegionDTO;
import io.omnitracing.alerthub.client.datacollector.dto.RelationSvrPaasDTO;
import io.omnitracing.alerthub.client.datacollector.dto.SvrTopologyDTO;
import io.omnitracing.alerthub.client.datacollector.dto.TencentPaasInstanceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstanceAddReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstancePageReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstanceUpdateReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.TencentInstancePageReq;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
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
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @create 2024/11/28 20:45
 */
@Service
public class PaasInstanceServiceImpl implements PaasInstanceService {

    @Autowired
    private DataCollectorClient dataCollectorClient;

    @Autowired
    private RelationSvrPaasService relationSvrPaasService;

    @Autowired
    private SvrTopologyImpl svrTopology;

    @Override
    public List<PaasInstanceDTO> saveBatch(PaasInstanceAddReq req) {
        req.setCreateBy(UserUtil.getUsername());
        return call("saveBatch", () -> dataCollectorClient.saveBatch(req));
    }

    @Override
    public PaasInstanceDTO update(PaasInstanceUpdateReq req) {
        req.setUpdateBy(UserUtil.getUsername());
        return call("update", () -> dataCollectorClient.update(req));
    }

    @Override
    public boolean delete(Long id) {
        String operator = UserUtil.getUsername();
        return call("delete", () -> dataCollectorClient.delete(id, operator));
    }

    @Override
    public PageResponseDto<PaasInstanceVO> page(PaasInstancePageReq req) {
        PageResponseDto<PaasInstanceVO>  page = new PageResponseDto<>();
        PageResponseDto<PaasInstanceDTO> response = call("page", () -> dataCollectorClient.page(req));
        if (response == null || CollectionUtils.isEmpty(response.getContent())) {
            return page;
        }
       page.setPageNo(response.getPageNo());
       page.setPageSize(response.getPageSize());
       page.setTotalCount(response.getTotalCount());

        // 查询服务列表
        List<RelationSvrPaasDTO> relationList = relationSvrPaasService.listAllByGroupId(req.getEnv(), req.getGroupId());
        if (CollectionUtils.isEmpty(relationList)) {
            return page;
        }
        Map<String, List<RelationSvrPaasDTO>> map = relationList.stream().collect(Collectors.groupingBy(RelationSvrPaasDTO::getInstanceId));
        // 查询上游拓扑
        Map<String, List<SvrTopologyDTO>> upDependsMap = new HashMap<>();
        List<SvrTopologyDTO> svrUpDependsList = svrTopology.queryUpDependsFromRemote(req.getEnv(), req.getType(), response.getContent().stream().map(o -> getHost(o.getIp(), o.getPort())).collect(Collectors.toList()));
        if (CollectionUtils.isNotEmpty(svrUpDependsList)) {
            upDependsMap = svrUpDependsList.stream().collect(Collectors.groupingBy(o -> getHost(o.getIp(), o.getPort())));
        }
        Map<String, List<SvrTopologyDTO>> finalUpDependsMap = upDependsMap;
        List<PaasInstanceVO> list = new ArrayList<>();
        response.getContent().forEach(instance -> {
            // 返回值
            PaasInstanceVO vo = new PaasInstanceVO();
            BeanUtils.copyProperties(instance, vo);
            list.add(vo);
            // 填充服务列表
            List<RelationSvrPaasDTO> relationSvrPaasList = map.get(vo.getInstanceId());
            if (CollectionUtils.isNotEmpty(relationSvrPaasList)) {
                List<String> serviceList = relationSvrPaasList.stream().map(RelationSvrPaasDTO::getServiceName).sorted(Comparator.comparing(o -> o)).collect(Collectors.toList());
                vo.setServiceList(serviceList);
            }
            // 查询上游拓扑
            List<SvrTopologyDTO> svrUpDependsTopologyList = finalUpDependsMap.get(getHost(vo.getIp(), vo.getPort()));
            if (CollectionUtils.isNotEmpty(svrUpDependsTopologyList)) {
                List<String> serviceList = svrUpDependsTopologyList.stream().map(SvrTopologyDTO::getServiceName).sorted(Comparator.comparing(o -> o)).collect(Collectors.toList());
                vo.setTopologyServiceList(serviceList);
            }
        });
        page.setContent(list);
        return page;
    }


    @Override
    public List<PaasInstanceDTO> listByInstanceId(String env, List<String> instanceIds) {
        if (CollectionUtils.isEmpty(instanceIds)) {
            return null;
        }
        return call("listByInstanceId", () -> dataCollectorClient.listByInstanceId(env, instanceIds));
    }

    @Override
    public List<RegionDTO> listRegion() {
        return call("listRegion", () -> dataCollectorClient.listRegion());
    }

    @Override
    public PageResponseDto<TencentPaasInstanceDTO> queryTencentInstance(TencentInstancePageReq req) {
        return call("queryTencentInstance", () -> dataCollectorClient.queryTencentInstance(req));
    }

    @Override
    public List<PaasInstanceTypeInfoDTO> listInstanceType(String env, Long groupId) {
        return call("listInstanceType", () -> dataCollectorClient.listInstanceType(env, groupId));
    }

    @Override
    public List<PaasInstanceDTO> listByInstanceIpList(String env, List<String> ips) {
        if (CollectionUtils.isEmpty(ips) || StringUtils.isBlank(env)) {
            return null;
        }
        List<PaasInstanceDTO> list = call("listByInstanceIpList", () -> dataCollectorClient.listByInstanceIpList(ips));
        if (CollectionUtils.isEmpty(list)) {
            return Collections.emptyList();
        }
        List<PaasInstanceDTO> rt = new ArrayList<>();
        Map<String, List<PaasInstanceDTO>> map = list.stream().collect(Collectors.groupingBy(PaasInstanceDTO::getIp));
        for (String ip : ips) {
            List<PaasInstanceDTO> dtos = map.get(ip);
            if (CollectionUtils.isEmpty(dtos)) {
                continue;
            }
            // 优先匹配环境相同的
            PaasInstanceDTO paasInstanceDTO = dtos.stream().filter(instance -> env.equals(instance.getEnv())).findFirst().orElse(null);
            if (paasInstanceDTO != null) {
                rt.add(paasInstanceDTO);
                continue;
            }
            // 没有匹配环境相同的，返回第一个
            PaasInstanceDTO dto = dtos.get(0);
            rt.add(dto);
        }
        return rt;
    }

    @Override
    public PaasInstanceDTO getByIpAndPort(String env, String ip, Integer port) {
        if (StringUtils.isBlank(env) || StringUtils.isBlank(ip) || port == null) {
            return null;
        }
        List<PaasInstanceDTO> list = call("listByInstanceIpList",
                () -> dataCollectorClient.listByInstanceIpList(Collections.singletonList(ip)));
        if (CollectionUtils.isEmpty(list)) {
            return null;
        }
        List<PaasInstanceDTO> listByEnv = list.stream().filter(instance -> env.equals(instance.getEnv())).collect(Collectors.toList());
        for (PaasInstanceDTO paasInstanceDTO : listByEnv) {
            if (port.equals(paasInstanceDTO.getPort())) {
                return paasInstanceDTO;
            }
        }
        // 没有找到指定环境的，返回第一个
        for (PaasInstanceDTO paasInstanceDTO : list) {
            if (port.equals(paasInstanceDTO.getPort())) {
                return paasInstanceDTO;
            }
        }
        return null;
    }

    @Override
    public List<PaasInstanceDTO> listByEnv(String env) {
        if (StringUtils.isBlank(env)) {
            return null;
        }
        return call("listByEnv", () -> dataCollectorClient.listByEnv(env));
    }


    /** Translates a data-collector transport/business failure into the runtime exception callers expect. */
    private <T> T call(String op, Call<T> call) {
        try {
            return call.run();
        } catch (IOException e) {
            throw new RuntimeException("data-collector paasInstance." + op + " failed", e);
        }
    }

    private interface Call<T> {
        T run() throws IOException;
    }

    private static String getHost(String ip, Integer port) {
        return String.format("%s:%s", ip, port);
    }
}
