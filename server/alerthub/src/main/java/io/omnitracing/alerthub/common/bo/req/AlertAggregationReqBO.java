package io.omnitracing.alerthub.common.bo.req;

import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.util.List;

/**
 * @create 2024/2/26 15:23
 * @description 统计图查询BO
 */
@Data
public class AlertAggregationReqBO {

    /**
     * 查询来源
     * @see io.omnitracing.alerthub.common.enums.AggregationQuerySourceEnum
     */
    private Integer source;
    /**
     * 统计图code
     *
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

    private Integer offset;

    private Integer pageNo;

    private Integer pageSize;

    private boolean allGroupQuery = false;

    /**
     * 业务组id集合
     */
    private List<Long> bizGroupIdList;

    /**
     * 用户组id集合
     */
    private List<Long> userGroupIdList;

    public static AlertAggregationReqBO newInstanceFromCopy(AlertAggregationReqBO alertAggregationReqBO) {
        if (alertAggregationReqBO == null) {
            return null;
        }
        AlertAggregationReqBO newObj = new AlertAggregationReqBO();
        BeanUtils.copyProperties(alertAggregationReqBO, newObj);
        return newObj;
    }
}
