package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.common.bo.req.AlertAggregationReqBO;
import io.omnitracing.alerthub.common.enums.SeverityEnum;
import io.omnitracing.alerthub.repository.domain.AlertEventPO;
import io.omnitracing.alerthub.repository.mapper.AlertEventMapper;
import io.omnitracing.alerthub.service.AlertEventService;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.web.controller.req.AlertAggregationReqVO;
import io.omnitracing.alerthub.web.controller.resp.AlertEventVO;
import io.omnitracing.alerthub.util.DateUtil;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

import static io.omnitracing.alerthub.DatasourceEnum.ERROR_LOG;

/**
 * @create 2024/1/17 15:38
 */
@Service
public class AlertEventServiceImpl extends ServiceImpl<AlertEventMapper, AlertEventPO> implements AlertEventService {

    @Resource
    private RedissonClient redisson;

    @Override
    public List<AlertEventVO> listEventByAlertId(List<String> alertIdList) {
        if (CollectionUtils.isEmpty(alertIdList)) {
            return Collections.emptyList();
        }
        List<AlertEventPO> list = this.list(new LambdaQueryWrapper<AlertEventPO>()
                .in(AlertEventPO::getAlertId, alertIdList));
        if (list == null) {
            return Collections.emptyList();
        }
        List<AlertEventVO> alertEventList = new ArrayList<>();
        for (AlertEventPO alertEventPO : list) {
            AlertEventVO alertEvent = new AlertEventVO();
            BeanUtils.copyProperties(alertEventPO, alertEvent);
            // 转义label
            alertEvent.setLabels(JsonUtils.toMap(alertEventPO.getLabels(), String.class, String.class));
            // 转义状态值
            StatusEnum statusEnum = StatusEnum.getByValue(alertEventPO.getStatus());
            SeverityEnum severityEnum = SeverityEnum.getByValue(alertEventPO.getSeverity());
            alertEvent.setStatus(statusEnum == null ? null : statusEnum.getCode());
            alertEvent.setSeverity(severityEnum == null ? null : severityEnum.getCode());
            alertEvent.setEventId(String.valueOf(alertEventPO.getId()));
            alertEvent.setEventTime(alertEventPO.getEventTime() <= 0 ? alertEventPO.getCreateAt().getTime() / 1000 : alertEventPO.getEventTime());
            alertEventList.add(alertEvent);
        }
        return alertEventList;
    }

    @Override
    public Integer countByGroupId(AlertAggregationReqBO alertAggregationReqBO,boolean excludeErrorLog) {
        LambdaQueryWrapper<AlertEventPO> queryWrapper = new LambdaQueryWrapper<>();
        if(!alertAggregationReqBO.isAllGroupQuery() && !CollectionUtils.isEmpty(alertAggregationReqBO.getBizGroupIdList())) {
           queryWrapper.in(AlertEventPO::getGroupId,alertAggregationReqBO.getBizGroupIdList());
        }
        if(excludeErrorLog){
            queryWrapper.ne(AlertEventPO::getDatasourceType,ERROR_LOG.getCode());
        }
        String startTime = DateUtil.formatDate(new Date(Long.valueOf(alertAggregationReqBO.getStartTime() + "000")));
        String endTime = DateUtil.formatDate(new Date(Long.valueOf(alertAggregationReqBO.getEndTime() + "000")));
        queryWrapper.between(AlertEventPO::getCreateAt,startTime,endTime);
        return this.getBaseMapper().selectCount(queryWrapper);
    }

    @Override
    public Integer countOriginErrorLog(AlertAggregationReqBO alertAggregationReqBO) {
        Integer aggregateResult = 0;
        for (Long groupId : alertAggregationReqBO.getBizGroupIdList()) {
            String cacheKey = String.format("n9e:group:errorcnt:%s", groupId);
            RBucket<Integer> cacheR = redisson.getBucket(cacheKey);
            Integer cacheCntResult = cacheR.get();
            if (null != cacheCntResult && cacheCntResult > 0) {
                aggregateResult = aggregateResult + cacheCntResult;
            }
        }
        return  aggregateResult;
    }

    @Override
    public List<Map<String,Integer>> getTopKAlert(AlertAggregationReqVO alertAggregationReqVO) {
        return this.getBaseMapper().selectTopK(alertAggregationReqVO.getStartTime()  , alertAggregationReqVO.getEndTime()  ,alertAggregationReqVO.getBizGroupId(), alertAggregationReqVO.getPageSize());
    }

    public List<AlertEventPO> listBetweenId(Long minId, Long maxId, int size) {
        if (minId == null || maxId == null || minId >= maxId) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<AlertEventPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.gt(AlertEventPO::getId, minId)
                .le(AlertEventPO::getId, maxId)
                .orderByAsc(AlertEventPO::getId)
                .last("LIMIT " + size);
        return this.getBaseMapper().selectList(queryWrapper);
    }

    public Long getMaxIdBeforeDayGap(int dayGap) {
        LocalDateTime thresholdTime = LocalDateTime.now().minusDays(dayGap);
        Long maxId = this.getBaseMapper().selectMaxIdByCreateAtBefore(
                Date.from(thresholdTime.atZone(ZoneId.systemDefault()).toInstant()));
        return maxId != null ? maxId : 0L;
    }

}
