package io.omnitracing.observation.datacollector.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.observation.datacollector.enums.ConfigStatusEnum;
import io.omnitracing.observation.datacollector.web.common.enums.PaasMetricUsageTypeEnum;
import io.omnitracing.observation.datacollector.web.mapper.PaasMetricMapper;
import io.omnitracing.observation.datacollector.web.model.PaasMetricPO;
import io.omnitracing.observation.datacollector.web.service.PaasMetricService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PaasMetricServiceImpl extends ServiceImpl<PaasMetricMapper, PaasMetricPO> implements PaasMetricService {

    @Override
    public List<PaasMetricPO> listBySharding(Integer total, Integer index) {
        return this.list(new LambdaQueryWrapper<PaasMetricPO>()
                .eq(PaasMetricPO::getStatus, ConfigStatusEnum.ENABLED.getCode())
//                .eq(PaasMetricPO::getUsageType, PaasMetricUsageTypeEnum.JOB.getCode())
                .last(" and id % " + total + " = " + index));
    }

    @Override
    public List<PaasMetricPO> listByUsageType(PaasMetricUsageTypeEnum usageTypeEnum) {
        return this.list(new LambdaQueryWrapper<PaasMetricPO>()
                .eq(PaasMetricPO::getStatus, ConfigStatusEnum.ENABLED.getCode())
                .eq(PaasMetricPO::getUsageType, usageTypeEnum.getCode())
        );
    }
}




