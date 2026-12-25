package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.common.bo.req.ApmIndexReqBO;

import java.util.List;
import java.util.Map;

/**
 * @create 2024/2/28 17:09
 * @description 从apm索引里面查询数据
 */
public interface ApmIndexService {

    /**
     * 查询服务的http异常率
     *
     * @param apmIndexReqBO
     * @return
     */
    Map<String,String> queryServiceHttpErrorRate(ApmIndexReqBO apmIndexReqBO);

    /**
     * 查询服务的dubbo异常率
     *
     * @param apmIndexReqBO
     * @return
     */
    Map<String,String> queryServiceDubboErrorRate(ApmIndexReqBO apmIndexReqBO);

    /**
     * 查询所有有dubbo采集指标的服务名
     *
     * @return
     */
    List<String> queryAllDubboMetricServiceName();


    /**
     * 查询所有有http采集指标的服务名
     *
     * @return
     */
    List<String> queryAllHttpMetricServiceName();
}
