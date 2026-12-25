package io.omnitracing.alerthub.service;


import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledHttpRespWrapperBO;
import io.omnitracing.alerthub.repository.domain.AlertNotifyRecordPO;
import io.omnitracing.alerthub.web.controller.resp.AlertNotifyRespVO;

import java.util.List;

/**
 * @date 2025/5/16
 * @description 告警通知记录service
 */
public interface AlertNotifyRecordService  {


    /**
     * 根据故障id批量查询
     *
     * @param incidentId
     * @return
     */
    List<AlertNotifyRecordPO> queryByIncidentId(String incidentId);

    /**
     * 查询告警结果
     *
     * @param incidentId
     * @return
     */
    List<AlertNotifyRespVO> queryNotifyResultByIncidentId(String incidentId);

    /**
     * 保存告警通知记录
     *
     * @param alertNotifyRecordPO
     * @return
     */
    boolean save(AlertNotifyRecordPO alertNotifyRecordPO);


    /**
     * 查询告警通知结果情况
     *
     * @param incidentId 故障id
     * @param batchId 通知流水id
     * @return
     */
    PhoneCalledHttpRespWrapperBO queryPhoneCalledRespByIncidentId(String incidentId,Long batchId);

}
