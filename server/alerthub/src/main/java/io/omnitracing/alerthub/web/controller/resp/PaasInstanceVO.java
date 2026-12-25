package io.omnitracing.alerthub.web.controller.resp;

import io.omnitracing.alerthub.client.datacollector.dto.PaasInstanceDTO;
import lombok.Data;

import java.util.List;

/**
 * @create 2025/6/24 16:49
 */
@Data
public class PaasInstanceVO extends PaasInstanceDTO {

    /**
     * 拓扑服务列表
     */
    private List<String> topologyServiceList;
}
