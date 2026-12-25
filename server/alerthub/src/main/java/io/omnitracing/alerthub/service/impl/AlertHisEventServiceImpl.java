package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.repository.domain.AlertHisEventPO;
import io.omnitracing.alerthub.repository.mapper.AlertHisEventMapper;
import io.omnitracing.alerthub.service.AlertHisEventService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;

/**
 * alert_his_event表对应的Service实现
 * 注意：该表使用first_trigger_time（秒级时间戳）作为时间字段，而非create_at
 */
@Service
public class AlertHisEventServiceImpl extends ServiceImpl<AlertHisEventMapper, AlertHisEventPO> implements AlertHisEventService {

    @Override
    public Long getMaxIdBeforeDayGap(int dayGap) {
        // alert_his_event表使用first_trigger_time（秒级时间戳）过滤，而非create_at
        long thresholdTimestamp = LocalDateTime.now().minusDays(dayGap)
                .atZone(ZoneId.systemDefault()).toEpochSecond();
        Long maxId = this.getBaseMapper().selectMaxIdByFirstTriggerTimeBefore(thresholdTimestamp);
        return maxId != null ? maxId : 0L;
    }

    @Override
    public List<AlertHisEventPO> listBetweenId(Long minId, Long maxId, int size) {
        if (minId == null || maxId == null || minId >= maxId) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<AlertHisEventPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.gt(AlertHisEventPO::getId, minId)
                .le(AlertHisEventPO::getId, maxId)
                .orderByAsc(AlertHisEventPO::getId)
                .last("LIMIT " + size);
        return this.getBaseMapper().selectList(queryWrapper);
    }
}
