package io.omnitracing.observation.core.remote;

import io.omnitracing.observation.core.model.metric.PromMetricData;
import feign.Headers;
import feign.Param;
import feign.RequestLine;

import java.util.List;
import java.util.Map;


/**
 * @create 2025/10/17 15:37
 * @description TODO
 */
public interface PrometheusFeignService {

    // 查询指标范围数据
    @RequestLine("GET /api/v1/query_range?query={query}&start={start}&end={end}&step={step}")
    @Headers("Content-Type: application/json;charset=UTF-8")
    PromMetricData queryRange(@Param("query") String query, @Param("start")Long startTime, @Param("end")Long endTime, @Param("step") Integer step);

    // 查询单个指标数据
    @RequestLine("GET /api/v1/query?query={query}&time={time}")
    @Headers("Content-Type: application/json;charset=UTF-8")
    PromMetricData querySingleDatePoint(@Param("query") String query, @Param("time")Long time);

    // 查询label值，可用于查询具体label值，也可以用来查询具有哪些指标(__name__)
    @RequestLine("GET /api/v1/label/{label}/values?match[]={match}&start={start}&end={end}&limit={limit}")
    @Headers("Content-Type: application/x-www-form-urlencoded")
    List<String> queryLabelValues(@Param("match") String match, @Param("label") String label, @Param("start")Long start, @Param("end")Long end, @Param("limit")Integer limit);

    // 查询所有上报指标名
    @RequestLine("GET /api/v1/label/__name__/values")
    @Headers("Content-Type: application/x-www-form-urlencoded")
    List<String> getALlMetricName();

    // 查询指定指标labels
    @RequestLine("GET /api/v1/labels?match[]={match}&start={start}&end={end}")
    @Headers("Content-Type: application/x-www-form-urlencoded")
    List<String> queryMetricLabels(@Param("match") String match, @Param("start")Long start, @Param("end")Long end);

    // 查询指标具体纬度和纬度值
    @RequestLine("GET /api/v1/series?match[]={match}&limit={limit}")
    @Headers("Content-Type: application/x-www-form-urlencoded")
    List<Map<String, String>> series(@Param("match") String match,@Param("limit")Integer limit);
}
