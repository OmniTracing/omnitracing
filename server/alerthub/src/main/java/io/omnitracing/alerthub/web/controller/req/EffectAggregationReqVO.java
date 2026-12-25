package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

/**
 * @create 2024/2/26 16:17
 * @description
 */
@Data
public class EffectAggregationReqVO {

    /**
     * 查询来源
     * @see io.omnitracing.alerthub.common.enums.AggregationQuerySourceEnum
     */
    private Integer source;

    /**
     * 测试那边请求的企业微信组id
     */
    private Integer groupId;

    /**
     * 统计图code
     * @see io.omnitracing.alerthub.common.enums.ChartEnum;
     */
    private Integer chartCode;

    /**
     * 开始查询时间
     */
    private Long startTime;

    /**
     * 截止查询时间
     */
    private Long endTime;

    private Integer pageNo;

    private Integer pageSize;
}
