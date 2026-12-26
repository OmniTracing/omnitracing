package io.omnitracing.alerthub.service.impl;

import io.omnitracing.alerthub.client.datacollector.DataCollectorClient;
import io.omnitracing.alerthub.service.PaasMetricService;
import io.omnitracing.alerthub.web.controller.resp.PaasMetricMapDTO;
import io.omnitracing.alerthub.client.datacollector.dto.PaasMetricDTO;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @create 2025/3/3 15:53
 */
@Service
public class PaasMetricServiceImpl implements PaasMetricService {

    @Autowired
    private DataCollectorClient dataCollectorClient;

    @Override
    public List<PaasMetricDTO> listAllMetric() {
        try {
            return dataCollectorClient.listAllMetricForDashBoard();
        } catch (IOException e) {
            throw new RuntimeException("data-collector paasMetric.listAllForDashBoard failed", e);
        }
    }

    @Override
    public List<PaasMetricMapDTO> listMetriMapByPaasType() {
        List<PaasMetricDTO> list = this.listAllMetric();
        if (CollectionUtils.isEmpty(list)) {
            return Collections.emptyList();
        }
        // 返回结果
        List<PaasMetricMapDTO> rt = new ArrayList<>();

        Map<String, List<PaasMetricDTO>> paasTypeMap = list.stream().collect(Collectors.groupingBy(PaasMetricDTO::getPaasType));
        for (Map.Entry<String, List<PaasMetricDTO>> entry : paasTypeMap.entrySet()) {
            List<PaasMetricMapDTO.PaasMetricMap> metricMapList = new ArrayList<>();
            rt.add(new PaasMetricMapDTO()
                    .setPaasType(entry.getKey())
                    .setMetricMapList(metricMapList));
            List<PaasMetricDTO> values = entry.getValue();
            if (CollectionUtils.isEmpty(values)) {
                continue;
            }
            // 按照指标分类
            Map<String, List<PaasMetricDTO>> cateMap = values.stream().collect(Collectors.groupingBy(PaasMetricDTO::getCategory));
            for (Map.Entry<String, List<PaasMetricDTO>> stringListEntry : cateMap.entrySet()) {
                metricMapList.add(new PaasMetricMapDTO.PaasMetricMap()
                        .setMetricType(stringListEntry.getKey())
                        .setMetricList(stringListEntry.getValue()));
            }
        }
        return rt;
    }
}
