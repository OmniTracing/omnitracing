package io.omnitracing.observation.core.web.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.observation.core.common.base.BaseExceptionCode;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.model.metric.LabelFilter;
import lombok.Data;

import java.util.List;
import java.util.Objects;

import static io.omnitracing.observation.core.service.impl.QueryMetricDataServiceImpl.CHART_DEFAULT_STEP;


/**
 * @create 2025/10/16 19:21
 * @description TODO
 */
@Data
public class QueryMetricDataReq {

    /**
     * 指标组id
     */
    @JsonProperty("metric_group_id")
    private Long metricGroupId;

    /**
     * 指标id
     */
    @JsonProperty("metric_id")
    private Long metricId;

    /**
     * 数据点间隔,默认60
     */
    @JsonProperty("step")
    private Integer step = CHART_DEFAULT_STEP;

    /**
     * 查询开始时间,秒级时间戳
     */

    @JsonProperty("start_time")
    private Long startTime;

    /**
     * 查询结束时间,秒级时间戳
     */
    @JsonProperty("end_time")
    private Long endTime;

    /**
     * 查单个数据时用，可为空
     */
    @JsonProperty("time")
    private Long time;

    /**
     * 查询纬度过滤条件
     */
    @JsonProperty("label_filters")
    private List<LabelFilter> labelFilters;

    /**
     * 聚合纬度
     */
    @JsonProperty("group_by")
    private List<String> groupBy;

    /**
     * 环境
     */
    @JsonProperty("namespace")
    private String namespace;

    public void verifyParam(){
        if (Objects.isNull(metricGroupId)) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "metric group id null");
        }

        if (Objects.isNull(metricId)){
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "metric id null");
        }

        if (Objects.isNull(startTime) || Objects.isNull(endTime)){
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "start time or end time null");
        }
    }

}
