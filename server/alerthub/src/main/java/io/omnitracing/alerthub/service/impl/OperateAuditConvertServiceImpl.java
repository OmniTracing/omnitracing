package io.omnitracing.alerthub.service.impl;

import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCallLogRespBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledDetailRespBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledHttpRespWrapperBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledTaskRespBO;
import io.omnitracing.alerthub.common.constants.PhoneCalledStatusConstants;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.common.enums.AuditStatusEnum;
import io.omnitracing.alerthub.dto.operate.AuditNotify;
import io.omnitracing.alerthub.repository.domain.AlertNotifyRecordPO;
import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
import io.omnitracing.alerthub.service.AlertNotifyRecordService;
import io.omnitracing.alerthub.service.OperateAuditConvertService;
import io.omnitracing.alerthub.web.controller.resp.AuditNotifyRespVO;
import io.omnitracing.alerthub.web.controller.resp.OperateAuditVO;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @date 2025/12/29
 * @description 告警审计记录service实现
 */
@Service
public class OperateAuditConvertServiceImpl implements OperateAuditConvertService {

    @Autowired
    private AlertNotifyRecordService alertNotifyRecordService;

    @Override
    public OperateAuditVO filledNotifyDetail(HubOperateAuditPO record, List<AlertNotifyRecordPO> alertNotifyRecordPOS) {
        OperateAuditVO auditVO = record.po2Vo();
        //通知类型事件
        if (!OperateAuditTypeEnum.I_NOTIFY.getCode().equals(auditVO.getType()) || auditVO.getDetail() == null) {
            return auditVO;
        }

        AuditNotify auditNotify = (AuditNotify) auditVO.getDetail();
        AuditNotifyRespVO notifyRespVO = this.convertFromAuditNotify(auditNotify);
        auditVO.setDetail(notifyRespVO);

        if (AlertChannelEnum.SINGLE_TELEPHONE.getCode().equals(auditNotify.getByCode()) ||
                AlertChannelEnum.BROADCAST_TELEPHONE.getCode().equals(auditNotify.getByCode())) {
            this.filledPhoneCalledDetail(notifyRespVO, auditNotify, record);
            return auditVO;
        }
        return auditVO;
    }

    /**
     * 填充电话语音告警详情
     */
    private void filledPhoneCalledDetail(AuditNotifyRespVO notifyRespVO, AuditNotify auditNotify, HubOperateAuditPO record) {
        Long batchId = auditNotify.getBatchId();
        String incidentId = record.getRefId();
        //查询q音接口查询告警详情
        PhoneCalledHttpRespWrapperBO phoneCalledResponse = alertNotifyRecordService.queryPhoneCalledRespByIncidentId(incidentId, batchId);
        if (phoneCalledResponse == null || phoneCalledResponse.getResponse() == null || phoneCalledResponse.getResponse().getData() == null) {
            return;
        }
        PhoneCalledTaskRespBO taskRespBO = phoneCalledResponse.getResponse().getData();
        //呼叫未结束，无记录可查询
        if (!PhoneCalledStatusConstants.PHONE_CALLED_FINISH_PARENT_STATUS_CODE.equals(taskRespBO.getParentStatus()) || CollectionUtils.isEmpty(taskRespBO.getDetail())) {
            return;
        }

        //获取每个人的通讯记录
        for (List<PhoneCalledDetailRespBO> phoneCalledDetailRespBOS : taskRespBO.getDetail()) {
            for (PhoneCalledDetailRespBO phoneCalledDetailRespBO : phoneCalledDetailRespBOS) {
                String receiverName = phoneCalledDetailRespBO.getReceiverName();
                Optional<AuditNotifyRespVO.AuditNotifyPersonsItemVO> auditNotifyPersonsItemVOOp = notifyRespVO.getPersons().stream().filter(notifyItem -> notifyItem.getPersonId().equals(receiverName)).findAny();
                if (!auditNotifyPersonsItemVOOp.isPresent()) {
                    continue;
                }
                List<PhoneCallLogRespBO> phoneCallLogRespBOS = phoneCalledDetailRespBO.getCallLog();
                List<AuditNotifyRespVO.NotifyDetailRespVO> phoneCallLogRespVOList = this.convertPhoneCalledBoToVoList(phoneCallLogRespBOS);
                //绑定该用户的电话拨打记录
                AuditNotifyRespVO.AuditNotifyPersonsItemVO personNotifyResult = auditNotifyPersonsItemVOOp.get();
                personNotifyResult.setNotifyDetailList(phoneCallLogRespVOList);
                //电话通知成功
                if (PhoneCalledStatusConstants.PHONE_CALLED_SUCCESS_STATUS_CODE.equals(phoneCalledDetailRespBO.getStatus())) {
                    personNotifyResult.setNotifyStatusMsg(AuditStatusEnum.SUCCESS.getDesc());
                    personNotifyResult.setNotifyStatusCode(AuditStatusEnum.SUCCESS.getCode());
                } else if (PhoneCalledStatusConstants.PHONE_CALLED_NOT_START_STATUS_CODE.equals(phoneCalledDetailRespBO.getStatus())) {
                    personNotifyResult.setNotifyStatusMsg(AuditStatusEnum.NOT_START_CALL.getDesc());
                    personNotifyResult.setNotifyStatusCode(AuditStatusEnum.NOT_START_CALL.getCode());
                } else {
                    personNotifyResult.setNotifyStatusMsg(AuditStatusEnum.FAILED.getDesc());
                    personNotifyResult.setNotifyStatusCode(AuditStatusEnum.FAILED.getCode());
                }
            }
        }
    }

    /**
     * 转换审计记录VO
     *
     * @param auditNotify
     * @return
     */
    private AuditNotifyRespVO convertFromAuditNotify(AuditNotify auditNotify) {
        AuditNotifyRespVO auditNotifyRespVO = new AuditNotifyRespVO();
        BeanUtils.copyProperties(auditNotify, auditNotifyRespVO);
        List<AuditNotifyRespVO.AuditNotifyPersonsItemVO> auditNotifyPersonsItemVOS = new ArrayList<>();
        for (AuditNotify.AuditNotifyPersonsItem person : auditNotify.getPersons()) {
            AuditNotifyRespVO.AuditNotifyPersonsItemVO personItem = new AuditNotifyRespVO.AuditNotifyPersonsItemVO();
            BeanUtils.copyProperties(person, personItem);
            auditNotifyPersonsItemVOS.add(personItem);
        }
        auditNotifyRespVO.setPersons(auditNotifyPersonsItemVOS);
        return auditNotifyRespVO;
    }

    /**
     * 电话通知记录转换
     *
     * @param phoneCallLogRespBOList
     * @return
     */
    public List<AuditNotifyRespVO.NotifyDetailRespVO> convertPhoneCalledBoToVoList(List<PhoneCallLogRespBO> phoneCallLogRespBOList) {
        List<AuditNotifyRespVO.NotifyDetailRespVO> phoneCallLogRespVOList = new ArrayList<>();
        if (phoneCallLogRespBOList != null) {
            for (PhoneCallLogRespBO phoneCallLog : phoneCallLogRespBOList) {
                AuditNotifyRespVO.NotifyDetailRespVO phoneCallLogRespVO = new AuditNotifyRespVO.NotifyDetailRespVO();
                phoneCallLogRespVO.setRequestTime(phoneCallLog.getCallTime());
                phoneCallLogRespVO.setRequestMsg(phoneCallLog.getCallStatusMsg());
                phoneCallLogRespVOList.add(phoneCallLogRespVO);
            }
        }
        return phoneCallLogRespVOList;
    }


}
