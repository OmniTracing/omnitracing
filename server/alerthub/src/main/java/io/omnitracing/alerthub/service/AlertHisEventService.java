package io.omnitracing.alerthub.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.alerthub.repository.domain.AlertHisEventPO;

import java.util.List;

/**
 * alert_his_event表对应的Service接口
 */
public interface AlertHisEventService extends IService<AlertHisEventPO> {

    /**
     * 根据日期间隔获取最大ID
     */
    Long getMaxIdBeforeDayGap(int dayGap);

    /**
     * 基于ID边界的分页查询
     */
    List<AlertHisEventPO> listBetweenId(Long minId, Long maxId, int size);
}
