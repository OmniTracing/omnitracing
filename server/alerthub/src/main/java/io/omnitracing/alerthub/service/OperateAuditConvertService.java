package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.repository.domain.AlertNotifyRecordPO;
import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
import io.omnitracing.alerthub.web.controller.resp.OperateAuditVO;

import java.util.List;

/**
 * @date 2025/12/29
 * @description 告警审计记录 转换service
 */
public interface OperateAuditConvertService {

    /**
     * 填充告警通知记录详情
     */
    OperateAuditVO filledNotifyDetail(HubOperateAuditPO record, List<AlertNotifyRecordPO> alertNotifyRecordPOS);
}
