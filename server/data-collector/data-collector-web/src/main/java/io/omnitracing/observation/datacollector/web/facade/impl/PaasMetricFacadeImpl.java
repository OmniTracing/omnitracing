package io.omnitracing.observation.datacollector.web.facade.impl;

import org.springframework.stereotype.Service;

import com.tcd.infra.dto.response.BaseRpcResponse;
import io.omnitracing.observation.datacollector.dto.PaasMetricDTO;
import io.omnitracing.observation.datacollector.facade.PaasMetricFacade;
import io.omnitracing.observation.datacollector.web.common.enums.PaasMetricUsageTypeEnum;
import io.omnitracing.observation.datacollector.web.model.PaasMetricPO;
import io.omnitracing.observation.datacollector.web.service.PaasMetricService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * @create 2025/3/4 17:35
 */
@Service
@Component
@Slf4j
public class PaasMetricFacadeImpl implements PaasMetricFacade {

    @Autowired
    private PaasMetricService paasMetricService;

    @Override
    public BaseRpcResponse<List<PaasMetricDTO>> listAllForDashBoard() {
        List<PaasMetricPO> list = paasMetricService.listByUsageType(PaasMetricUsageTypeEnum.DASHBOARD);
        if (CollectionUtils.isEmpty(list)) {
            return BaseRpcResponse.build(null);

        }
        return BaseRpcResponse.build(list.stream().map(PaasMetricPO::model2vo).collect(Collectors.toList()));
    }
}
