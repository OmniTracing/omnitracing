package io.omnitracing.alerthub.web.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.model.BasePageResponse;
import io.omnitracing.alerthub.repository.domain.AlertNotifyRecordPO;
import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
import io.omnitracing.alerthub.service.AlertNotifyRecordService;
import io.omnitracing.alerthub.service.OperateAuditConvertService;
import io.omnitracing.alerthub.service.OperateAuditService;
import io.omnitracing.alerthub.web.controller.req.OperateAuditReq;
import io.omnitracing.alerthub.web.controller.resp.OperateAuditVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;


/**
 * 操作记录
 */
@RestController
@RequestMapping("/audit")
public class OperateAuditController {

    @Autowired
    private OperateAuditService operateAuditService;
    @Autowired
    private AlertNotifyRecordService alertNotifyRecordService;
    @Autowired
    private OperateAuditConvertService auditConvertService;

    /**
     * 故障记录
     *
     * @param req
     */
    @GetMapping("/feed")
    public BasePageResponse<OperateAuditVO> feed(OperateAuditReq req) {
        List<OperateAuditVO> list = new ArrayList<>();
        if (req == null) {
            return new BasePageResponse<>(new BasePageData<>(false, list, 0L));
        }
        Page<HubOperateAuditPO> page = operateAuditService.page(req);
        List<AlertNotifyRecordPO> alertNotifyRecordPOS = alertNotifyRecordService.queryByIncidentId(req.getRefId());
        if (page.getRecords() != null) {
            for (HubOperateAuditPO record : page.getRecords()) {
                list.add(auditConvertService.filledNotifyDetail(record, alertNotifyRecordPOS));
            }
        }
        return new BasePageResponse<>(new BasePageData<>(page.hasNext(), list, page.getTotal()));
    }
}
