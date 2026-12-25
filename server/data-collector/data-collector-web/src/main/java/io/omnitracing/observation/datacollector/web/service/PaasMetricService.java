package io.omnitracing.observation.datacollector.web.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.observation.datacollector.web.common.enums.PaasMetricUsageTypeEnum;
import io.omnitracing.observation.datacollector.web.model.PaasMetricPO;

import java.util.List;

/**
 * @description 针对表【paas_metric(paas指标表)】的数据库操作Service
 * @createDate 2024-12-05 11:27:09
 */
public interface PaasMetricService extends IService<PaasMetricPO> {

    /**
     * 定时任务，根据类型查询指标信息
     *
     * @return
     */
    List<PaasMetricPO> listBySharding(Integer total, Integer index);

    /**
     * 根据指标使用类型查询
     * @param usageTypeEnum
     * @return
     */
    List<PaasMetricPO> listByUsageType(PaasMetricUsageTypeEnum usageTypeEnum);


}
