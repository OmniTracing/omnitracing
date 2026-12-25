package io.omnitracing.alerthub.common.bo.req;

import lombok.Data;

/**
 * @create 2024/4/9 16:15
 * @description 请求普罗米修斯的请求结构体
 */
@Data
public class PrometheusReqBO {

    //请求sql
    private String query;

    //秒单位
    private Long time;

    //查询时间，秒单位
    private Long start;

    //查询时间，秒单位
    private Long end;
}
