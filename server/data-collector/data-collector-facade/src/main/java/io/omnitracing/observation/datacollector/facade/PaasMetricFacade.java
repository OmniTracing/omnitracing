package io.omnitracing.observation.datacollector.facade;

import com.tcd.infra.dto.response.BaseRpcResponse;
import io.omnitracing.observation.datacollector.dto.PaasMetricDTO;

import java.util.List;

/**
 * @create 2025/3/4 17:33
 */
public interface PaasMetricFacade {


    /**
     * 获取paas监控信息
     * @return
     */
    BaseRpcResponse<List<PaasMetricDTO>> listAllForDashBoard();

}
