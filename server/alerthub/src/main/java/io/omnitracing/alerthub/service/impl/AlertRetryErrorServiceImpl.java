package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.repository.domain.AlertRetryErrorRecordPO;
import io.omnitracing.alerthub.repository.mapper.AlertRetryErrorRecordMapper;
import io.omnitracing.alerthub.service.AlertRetryErrorRecordService;
import org.springframework.stereotype.Service;

/**
 * @create 2024/12/5 10:50
 * @description
 */
@Service
public class AlertRetryErrorServiceImpl extends ServiceImpl<AlertRetryErrorRecordMapper, AlertRetryErrorRecordPO> implements AlertRetryErrorRecordService {

    @Override
    public void record(AlertRetryErrorRecordPO alertRetryErrorRecordPO) {
        this.getBaseMapper().insert(alertRetryErrorRecordPO);
    }
}
