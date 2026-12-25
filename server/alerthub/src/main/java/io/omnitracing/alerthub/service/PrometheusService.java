package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.common.bo.req.PrometheusReqBO;

import java.util.Map;

/**
 * @create 2024/4/9 16:07
 * @description
 */
public interface PrometheusService {

    /**
     * 查询prometheus的指标
     *
     * @param prometheusReqBO
     * @return
     */
    String query(PrometheusReqBO prometheusReqBO);

    /**
     * 查询prometheus的指标
     *
     * @param prometheusReqBO
     * @param clazz
     * @return
     */
    <T>T query(PrometheusReqBO prometheusReqBO,Class<T> clazz);
}
