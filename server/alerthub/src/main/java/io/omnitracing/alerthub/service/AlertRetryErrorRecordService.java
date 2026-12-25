package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.repository.domain.AlertRetryErrorRecordPO;

/**
 * @create 2024/12/5 10:49
 * @description
 */
public interface AlertRetryErrorRecordService {

    void record(AlertRetryErrorRecordPO alertRetryErrorRecordPO);
}
