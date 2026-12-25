package io.omnitracing.alerthub.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.dto.n9e.N9eResponse;
import io.omnitracing.alerthub.dto.n9e.TopologyDepends;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.util.http.HttpFluentUtil;
import io.omnitracing.alerthub.client.datacollector.dto.SvrTopologyDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * @create 2025/3/28 14:32
 */
@Service
@Slf4j
public class SvrTopologyImpl {

    @Autowired
    private ApolloApplicationConfig apolloValueConfig;

    /**
     * 通过key查询本地缓存
     */
    private final LoadingCache<String, List<SvrTopologyDTO>> cache = Caffeine.newBuilder()
            .maximumSize(10000L)
            .expireAfterWrite(30L, TimeUnit.MINUTES)
            .refreshAfterWrite(10, TimeUnit.SECONDS)
            .build(this::queryFromRemote);


    /**
     * 查询服务的所有的拓扑关系
     *
     * @param env
     * @return
     */
    public List<SvrTopologyDTO> listAllServiceTopology(String env) {
        return cache.get(env);
    }

    /**
     * 从远程查询
     *
     * @param env
     * @return
     */
    public List<SvrTopologyDTO> queryFromRemote(String env) {
        List<SvrTopologyDTO> list = new ArrayList<>();
        if (StringUtils.isBlank(env) || StringUtils.isBlank(apolloValueConfig.getQueryDependsUrl())) {
            return list;
        }
        try {
            String json = HttpFluentUtil.get(apolloValueConfig.getQueryDependsUrl())
                    .addParameter("namespace", env)
                    .asString();
            if (StringUtils.isBlank(json)) {
                return list;
            }
            N9eResponse<List<TopologyDepends>> object = JsonUtils.toObject(json, new TypeReference<N9eResponse<List<TopologyDepends>>>() {
            });
            return dealData(object.getDat());
        } catch (IOException e) {
            log.error("listAllServiceTopology query error", e);
        }
        return list;
    }

    /**
     * 查询某个paas节点的上游依赖服务
     *
     * @param env
     * @return
     */
    public List<SvrTopologyDTO> queryUpDependsFromRemote(String env, String nodeType, List<String> nodeNames) {
        List<SvrTopologyDTO> list = new ArrayList<>();
        if (StringUtils.isBlank(env) || StringUtils.isBlank(apolloValueConfig.getQueryUpDependsUrl()) || CollectionUtils.isEmpty(nodeNames)) {
            return list;
        }
        try {
            String json = HttpFluentUtil.get(apolloValueConfig.getQueryUpDependsUrl())
                    .addParameter("namespace", env)
//                    .addParameter("nodeType", nodeType)
                    .addParameter("nodeNames", String.join(",", nodeNames))
                    .asString();
            log.info("queryUpDependsFromRemote json:{}", String.join(",", nodeNames));
            if (StringUtils.isBlank(json)) {
                return list;
            }
            N9eResponse<List<TopologyDepends>> object = JsonUtils.toObject(json, new TypeReference<N9eResponse<List<TopologyDepends>>>() {
            });
            return dealData(object.getDat());
        } catch (IOException e) {
            log.error("listAllServiceTopology query error", e);
        }
        return list;
    }

    /**
     * 处理返回数据
     * @param topologyDependsList
     * @return
     */
    private List<SvrTopologyDTO> dealData(List<TopologyDepends> topologyDependsList) {
        List<SvrTopologyDTO> list = new ArrayList<>();
        if (CollectionUtils.isEmpty(topologyDependsList)) {
            return list;
        }
        for (TopologyDepends topologyDepends : topologyDependsList) {
            String calledNodeName = topologyDepends.getCalledNodeName();
            String ip = "";
            int port = -1;
            if (StringUtils.isNotBlank(calledNodeName)) {
                String[] split = calledNodeName.split(":");
                if (split.length == 2) {
                    ip = split[0];
                    port = NumberUtils.toInt(split[1], -1);
                }
            }
            list.add(new SvrTopologyDTO()
                    .setServiceName(topologyDepends.getNodeName())
                    .setIp(ip)
                    .setPort(port)
                    .setType(topologyDepends.getNodeType())
            );
        }
        return list;
    }
}
