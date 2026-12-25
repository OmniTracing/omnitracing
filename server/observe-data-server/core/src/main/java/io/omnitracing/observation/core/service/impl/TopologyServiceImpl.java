package io.omnitracing.observation.core.service.impl;

import io.omnitracing.observation.core.common.base.BaseResponse;
import io.omnitracing.observation.core.model.topology.VertexDataModel;
import io.omnitracing.observation.core.service.TopologyService;
import io.omnitracing.observation.core.storage.topology.TopologyStorage;
import io.omnitracing.observation.core.web.response.VertexDataResp;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * @date 2026/8/10
 * @description 拓扑数据服务实现
 */
@Service
public class TopologyServiceImpl implements TopologyService {

    @Autowired
    private TopologyStorage topologyStorage;

    @Override
    public BaseResponse<List<VertexDataResp>> queryDownstreamNodes(String serviceName, String namespace) {
        List<VertexDataModel> nodes = topologyStorage.queryDownstreamNodes(serviceName, namespace);
        return BaseResponse.build(convert(nodes));
    }

    @Override
    public BaseResponse<List<VertexDataResp>> queryUpstreamNodes(String serviceName, String namespace) {
        List<VertexDataModel> nodes = topologyStorage.queryUpstreamNodes(serviceName, namespace);
        return BaseResponse.build(convert(nodes));
    }

    /**
     * 将 storage 层的点模型列表转换为对外返回的 Resp 列表
     */
    private List<VertexDataResp> convert(List<VertexDataModel> nodes) {
        List<VertexDataResp> respList = new ArrayList<>();
        if (nodes == null || nodes.isEmpty()) {
            return respList;
        }
        for (VertexDataModel model : nodes) {
            VertexDataResp resp = new VertexDataResp();
            resp.setId(model.getId());
            resp.setTags(model.getTags());
            respList.add(resp);
        }
        return respList;
    }
}
