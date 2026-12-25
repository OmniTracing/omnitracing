package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.web.controller.resp.PaasMetricMapDTO;
import io.omnitracing.alerthub.client.datacollector.dto.PaasMetricDTO;

import java.util.List;

/**
 * @create 2025/3/3 15:48
 */
public interface PaasMetricService {

    /**
     * 获取所有指标
     *
     * @return
     */
    List<PaasMetricDTO> listAllMetric();


    /**
     * 通过paas指标类型获取监控指标
     * @return
     */
    List<PaasMetricMapDTO> listMetriMapByPaasType();

}
