package io.omnitracing.alerthub.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.alerthub.common.bo.req.AlertAggregationReqBO;
import io.omnitracing.alerthub.repository.domain.AlertEventPO;
import io.omnitracing.alerthub.web.controller.req.AlertAggregationReqVO;
import io.omnitracing.alerthub.web.controller.resp.AlertEventVO;

import java.util.List;
import java.util.Map;

/**
 * @create 2024/1/17 15:38
 */
public interface AlertEventService extends IService<AlertEventPO> {

    /**
     * 通过alert id查询
     *
     * @param alertIdList
     * @return
     */
    List<AlertEventVO> listEventByAlertId(List<String> alertIdList);

    /**
     * 查询业务组告警事件数量
     *
     * @param alertAggregationReqBO
     * @return
     */
    Integer countByGroupId(AlertAggregationReqBO alertAggregationReqBO, boolean excludeErrorLog);

    /**
     * 统计原始ERROR 日志数量
     * @param alertAggregationReqBO
     * @return
     */
    Integer countOriginErrorLog(AlertAggregationReqBO alertAggregationReqBO);

    /**
     * 获取头部最多的告警
     * @param topK
     * @return
     */
    List<Map<String,Integer>> getTopKAlert(AlertAggregationReqVO alertAggregationReqVO);
}
