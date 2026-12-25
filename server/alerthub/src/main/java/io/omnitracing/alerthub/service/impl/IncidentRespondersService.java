package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.common.bo.req.HisIncidentResponderReqBO;
import io.omnitracing.alerthub.common.bo.resp.HisIncidentRespondersCountRespBO;
import io.omnitracing.alerthub.common.bo.resp.HisIncidentRespondersDataRespBO;
import io.omnitracing.alerthub.repository.domain.HisIncidentRespondersPO;
import io.omnitracing.alerthub.repository.mapper.HisIncidentRespondersMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Date;
import java.util.List;

@Service
public class IncidentRespondersService extends ServiceImpl<HisIncidentRespondersMapper, HisIncidentRespondersPO> {

    public List<HisIncidentRespondersCountRespBO> countIncident(HisIncidentResponderReqBO hisIncidentResponderReqBO) {
        return this.getBaseMapper().countUserIncident(hisIncidentResponderReqBO.getResponderList(), hisIncidentResponderReqBO.getStartTime(), hisIncidentResponderReqBO.getEndTime());
    }

    public List<HisIncidentRespondersCountRespBO> countUserNotAckIncident(HisIncidentResponderReqBO hisIncidentResponderReqBO) {
        return this.getBaseMapper().countUserNotAckIncident(hisIncidentResponderReqBO.getResponderList(), hisIncidentResponderReqBO.getStartTime(), hisIncidentResponderReqBO.getEndTime());
    }

    public List<HisIncidentRespondersCountRespBO> countResponderAck(HisIncidentResponderReqBO hisIncidentResponderReqBO) {
        return this.getBaseMapper().countResponderAck(hisIncidentResponderReqBO.getResponderList(), hisIncidentResponderReqBO.getStartTime(), hisIncidentResponderReqBO.getEndTime());
    }

    public List<HisIncidentRespondersCountRespBO> countResponderClose(HisIncidentResponderReqBO hisIncidentResponderReqBO) {
        return this.getBaseMapper().countResponderClose(hisIncidentResponderReqBO.getResponderList(), hisIncidentResponderReqBO.getStartTime(), hisIncidentResponderReqBO.getEndTime());
    }

    public Integer queryAckTimeByOffset(HisIncidentResponderReqBO hisIncidentResponderReqBO) {
        return this.getBaseMapper().queryAckTimeByOffset(hisIncidentResponderReqBO.getResponder(), hisIncidentResponderReqBO.getOffset(), hisIncidentResponderReqBO.getStartTime(), hisIncidentResponderReqBO.getEndTime());
    }

    public Integer queryCloseTimeByOffset(HisIncidentResponderReqBO hisIncidentResponderReqBO) {
        return this.getBaseMapper().queryCloseTimeByOffset(hisIncidentResponderReqBO.getResponder(), hisIncidentResponderReqBO.getOffset(), hisIncidentResponderReqBO.getStartTime(), hisIncidentResponderReqBO.getEndTime());
    }

    public List<HisIncidentRespondersDataRespBO> countMaxAndAvgCloseTimeCost(HisIncidentResponderReqBO hisIncidentResponderReqBO) {
        return this.getBaseMapper().countMaxAndAvgCloseTimeCost(hisIncidentResponderReqBO.getResponderList(),hisIncidentResponderReqBO.getStartTime(),hisIncidentResponderReqBO.getEndTime());
    }

    public List<HisIncidentRespondersDataRespBO> countMaxAndAvgAckTimeCost(HisIncidentResponderReqBO hisIncidentResponderReqBO) {
        return this.getBaseMapper().countMaxAndAvgAckTimeCost(hisIncidentResponderReqBO.getResponderList(),hisIncidentResponderReqBO.getStartTime(),hisIncidentResponderReqBO.getEndTime());
    }

    public List<HisIncidentRespondersPO> queryInIncidentIds(List<String> incidentIds) {
        LambdaQueryWrapper<HisIncidentRespondersPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(HisIncidentRespondersPO::getIncidentId, incidentIds);
        return this.getBaseMapper().selectList(queryWrapper);
    }

    // 基于ID边界的分页查询
    public List<HisIncidentRespondersPO> listBetweenId(Long minId, Long maxId, int size) {
        if (minId == null || maxId == null || minId >= maxId) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<HisIncidentRespondersPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.gt(HisIncidentRespondersPO::getId, minId)
                .le(HisIncidentRespondersPO::getId, maxId)
                .orderByAsc(HisIncidentRespondersPO::getId)
                .last("LIMIT " + size);
        return this.getBaseMapper().selectList(queryWrapper);
    }

    //根据时间间隔获取最大ID
    public Long getMaxIdBeforeDayGap(int dayGap) {
        LocalDateTime thresholdTime = LocalDateTime.now().minusDays(dayGap);
        // 直接调用 Mapper 的 MAX(id) 方法，性能更优
        Long maxId = this.getBaseMapper().selectMaxIdByCreateAtBefore(
                Date.from(thresholdTime.atZone(ZoneId.systemDefault()).toInstant()));
        return maxId != null ? maxId : 0L;
    }

}
