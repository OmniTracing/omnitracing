package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.common.bo.req.ApmIndexReqBO;
import io.omnitracing.alerthub.common.bo.req.PrometheusReqBO;
import io.omnitracing.alerthub.common.bo.resp.APMIndexRespBO;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.ApmIndexService;
import io.omnitracing.alerthub.service.PrometheusService;
import io.omnitracing.alerthub.util.http.HttpFluentUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.*;

/**
 * @create 2024/2/28 17:09
 * @description 从apm索引里面查询数据
 */
@Service
@Slf4j
public class ApmIndexServiceImpl implements ApmIndexService {

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private PrometheusService prometheusService;

    @Override
    public Map<String, String> queryServiceHttpErrorRate(ApmIndexReqBO apmIndexReqBO) {
        return queryApmIndex(apmIndexReqBO, "http_error_rate");
    }

    @Override
    public Map<String, String> queryServiceDubboErrorRate(ApmIndexReqBO apmIndexReqBO) {
        return queryApmIndex(apmIndexReqBO, "dubbo_error_rate");
    }


    @Override
    public List<String> queryAllDubboMetricServiceName() {
        return queryMetricServiceName(apolloApplicationConfig.getQueryDubboMetricServiceNameRule());
    }

    @Override
    public List<String> queryAllHttpMetricServiceName() {
        return queryMetricServiceName(apolloApplicationConfig.getQueryHttpMetricServiceNameRule());
    }

    private Map<String, String> queryApmIndex(ApmIndexReqBO apmIndexReqBO, String ruleType) {
        Map<String, String> ruleMap = JSON.parseObject(apolloApplicationConfig.getPrometheusRule(), Map.class);
        String ruleScript = ruleMap.get(ruleType);
        PrometheusReqBO prometheusReqBO = new PrometheusReqBO();
        StringJoiner stj = new StringJoiner("|");
        apmIndexReqBO.getServiceNameList().forEach(serviceName -> stj.add(serviceName));
        prometheusReqBO.setQuery(ruleScript.replaceAll(AlertDispatcherConstants.SERVICE_NAME_PROMQL, stj.toString()));
        if (apmIndexReqBO.getStartTime() != null) {
            prometheusReqBO.setStart(apmIndexReqBO.getStartTime());
        }
        if (apmIndexReqBO.getEndTime() != null) {
            prometheusReqBO.setEnd(apmIndexReqBO.getEndTime());
        }
        Map<String, String> errorRateMap = new HashMap<>();
        for (APMIndexRespBO.Result result : extractResults(prometheusService.query(prometheusReqBO, APMIndexRespBO.class))) {
            String serviceName = result.getMetric() == null ? null : result.getMetric().getServiceName();
            if (serviceName == null) {
                continue;
            }
            Object[] valueArr = result.getValue();
            errorRateMap.put(serviceName, valueArr != null && valueArr.length == 2 ? String.valueOf(valueArr[1]) : "");
        }
        return errorRateMap;
    }

    private List<String> queryMetricServiceName(String ruleContent) {
        PrometheusReqBO prometheusReqBO = new PrometheusReqBO();
        prometheusReqBO.setQuery(ruleContent);
        List<String> serviceNameList = new ArrayList<>();
        for (APMIndexRespBO.Result result : extractResults(prometheusService.query(prometheusReqBO, APMIndexRespBO.class))) {
            if (result.getMetric() != null && result.getMetric().getServiceName() != null) {
                serviceNameList.add(result.getMetric().getServiceName());
            }
        }
        return serviceNameList;
    }

    private List<APMIndexRespBO.Result> extractResults(APMIndexRespBO resp) {
        if (resp == null || !resp.isSuccess() || resp.getData() == null || resp.getData().getResult() == null) {
            return Collections.emptyList();
        }
        return resp.getData().getResult();
    }

}
