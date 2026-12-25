package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.common.bo.resp.AlertNotifyRespBO;
import io.omnitracing.alerthub.common.bo.resp.MopsPhoneAlertRespBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledDetailRespBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledHttpRespBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledHttpRespWrapperBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledTaskRespBO;
import io.omnitracing.alerthub.common.constants.PhoneCalledStatusConstants;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.repository.domain.AlertNotifyRecordPO;
import io.omnitracing.alerthub.repository.mapper.AlertNotifyRecordMapper;
import io.omnitracing.alerthub.service.AlertNotifyRecordService;
import io.omnitracing.alerthub.web.controller.resp.AlertNotifyRespVO;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.util.http.HttpFluentUtil;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @date 2025/5/16
 * @description 告警通知记录service实现
 */
@Service
public class AlertNotifyRecordServiceImpl extends ServiceImpl<AlertNotifyRecordMapper, AlertNotifyRecordPO> implements AlertNotifyRecordService {

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    @Override
    public List<AlertNotifyRecordPO> queryByIncidentId(String incidentId) {
        LambdaQueryWrapper<AlertNotifyRecordPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AlertNotifyRecordPO::getIncidentId, incidentId);
        return super.getBaseMapper().selectList(queryWrapper);
    }

    @Override
    public boolean save(AlertNotifyRecordPO entity) {
        return super.save(entity);
    }

    @Override
    public List<AlertNotifyRespVO> queryNotifyResultByIncidentId(String incidentId) {
        if (StringUtils.isEmpty(incidentId)) {
            return Collections.emptyList();
        }
        List<AlertNotifyRecordPO> notifyRecord = this.queryByIncidentId(incidentId);
        if (CollectionUtils.isEmpty(notifyRecord)) {
            return Collections.emptyList();
        }
        List<AlertNotifyRespVO> alertNotifyRespVOS  = new ArrayList<>();
        for (AlertNotifyRecordPO alertNotifyRecordPO : notifyRecord) {
            AlertNotifyRespVO alertNotifyRespVO = new AlertNotifyRespVO();
            List<AlertNotifyRespBO> eachChannelNotifyResultList = JSON.parseArray(alertNotifyRecordPO.getNotifyResult(),AlertNotifyRespBO.class);
            alertNotifyRespVO.setAlertNotifyRespBOList(eachChannelNotifyResultList);
            alertNotifyRespVOS.add(alertNotifyRespVO);
        }
        return alertNotifyRespVOS;
    }

    @Override
    public PhoneCalledHttpRespWrapperBO queryPhoneCalledRespByIncidentId(String incidentId, Long batchId) {
        if (StringUtils.isBlank(incidentId) || batchId == null) {
            return null;
        }
        List<AlertNotifyRecordPO> notifyRecordPOS = this.queryByIncidentId(incidentId);
        for (AlertNotifyRecordPO notifyRecordPO : notifyRecordPOS) {
            if(notifyRecordPO.getBatchId() == null || !notifyRecordPO.getBatchId().equals(batchId)){
                continue;
            }
            List<Integer> alertChannelList = JsonUtils.toList(notifyRecordPO.getAlertChannels(),Integer.class);
            if (CollectionUtils.isEmpty(alertChannelList)) {
                continue;
            }
            if (!isContainPhoneCallChannel(alertChannelList)) {
                continue;
            }
            PhoneCalledHttpRespWrapperBO respWrapperBO = this.fetchPhoneCalledResp(notifyRecordPO);
            if (respWrapperBO != null) {
                return respWrapperBO;
            }
        }
        return null;
    }

    /**
     * 根据通知记录获取电话呼叫任务的查询结果
     *
     * @param notifyRecordPO 告警通知记录
     * @return 电话呼叫任务查询结果，若无法获取则返回null
     */
    private PhoneCalledHttpRespWrapperBO fetchPhoneCalledResp(AlertNotifyRecordPO notifyRecordPO) {
        List<AlertNotifyRespBO> alertNotifyRespBOList = JsonUtils.toList(notifyRecordPO.getNotifyResult(), AlertNotifyRespBO.class);
        Optional<AlertNotifyRespBO> hasSinglePhoneCallChannel = alertNotifyRespBOList.stream().filter(alertNotifyRespBO ->
                AlertChannelEnum.SINGLE_TELEPHONE.getCode().equals(alertNotifyRespBO.getAlertChannel()))
                .findFirst();

        //包含单播渠道
        if (hasSinglePhoneCallChannel.isPresent()) {
            MopsPhoneAlertRespBO mopsPhoneAlertRespBO = JsonUtils.toObject(hasSinglePhoneCallChannel.get().getExt(), MopsPhoneAlertRespBO.class);
            if (mopsPhoneAlertRespBO == null || StringUtils.isBlank(mopsPhoneAlertRespBO.getTaskId())) {
                log.warn("taskId is blank");
                return null;
            }

            String requestUrl = String.format(apolloApplicationConfig.getPhoneCalledTaskQueryUrl(), mopsPhoneAlertRespBO.getTaskId());
            try {
                String result = HttpFluentUtil.post(requestUrl).asString();
                return JsonUtils.toObject(result, PhoneCalledHttpRespWrapperBO.class);
            } catch (Exception e) {
                log.error("request phone called task status query failed", e);
            }
        }

        Optional<AlertNotifyRespBO> hasBroadcastPhoneCallChannel = alertNotifyRespBOList.stream().filter(alertNotifyRespBO ->
                        AlertChannelEnum.BROADCAST_TELEPHONE.getCode().equals(alertNotifyRespBO.getAlertChannel()))
                .findFirst();

        //包含广播渠道
        if (hasBroadcastPhoneCallChannel.isPresent()) {
            List<MopsPhoneAlertRespBO> mopsPhoneAlertRespBOs = JsonUtils.toList(hasBroadcastPhoneCallChannel.get().getExt(), MopsPhoneAlertRespBO.class);
            if (CollectionUtils.isEmpty(mopsPhoneAlertRespBOs)) {
                log.warn("mopsPhoneAlertRespBOs is empty");
                return null;
            }

            PhoneCalledHttpRespWrapperBO broadcastPhoneCallResp = new PhoneCalledHttpRespWrapperBO();

            //并发调用第三方接口获取每个任务的通话详情，聚合所有用户的对话记录
            List<List<PhoneCalledDetailRespBO>> allUserCallDetailList = mopsPhoneAlertRespBOs.parallelStream()
                    .map(mopsPhoneAlertRespBO -> {
                        String requestUrl = String.format(apolloApplicationConfig.getPhoneCalledTaskQueryUrl(), mopsPhoneAlertRespBO.getTaskId());
                        try {

                            String result = HttpFluentUtil.post(requestUrl).readTimeout(3000).asString();
                            PhoneCalledHttpRespWrapperBO resp = JsonUtils.toObject(result, PhoneCalledHttpRespWrapperBO.class);
                            if (resp == null || resp.getResponse() == null
                                    || resp.getResponse().getData() == null
                                    || CollectionUtils.isEmpty(resp.getResponse().getData().getDetail())) {
                                return Collections.<List<PhoneCalledDetailRespBO>>emptyList();
                            }

                            return resp.getResponse().getData().getDetail();
                        } catch (Exception e) {
                            log.error("request phone called task status query failed", e);
                            return Collections.<List<PhoneCalledDetailRespBO>>emptyList();
                        }
                    })
                    .filter(CollectionUtils::isNotEmpty)
                    .flatMap(List::stream)
                    .collect(Collectors.toList());

            //聚合所有人的对话记录
            PhoneCalledTaskRespBO phoneCalledTaskRespBO =new PhoneCalledTaskRespBO();
            phoneCalledTaskRespBO.setDetail(allUserCallDetailList);
            phoneCalledTaskRespBO.setParentStatus(PhoneCalledStatusConstants.PHONE_CALLED_FINISH_PARENT_STATUS_CODE);
            PhoneCalledHttpRespBO phoneCalledHttpRespBO = new PhoneCalledHttpRespBO();
            phoneCalledHttpRespBO.setData(phoneCalledTaskRespBO);
            broadcastPhoneCallResp.setResponse(phoneCalledHttpRespBO);
            return broadcastPhoneCallResp;
        }

        return null;
    }

    private boolean isContainPhoneCallChannel(List<Integer> alertChannelList) {
        if (CollectionUtils.isEmpty(alertChannelList)) {
            return false;
        }
        return alertChannelList.contains(AlertChannelEnum.SINGLE_TELEPHONE.getCode()) || alertChannelList.contains(AlertChannelEnum.BROADCAST_TELEPHONE.getCode());
    }
}
