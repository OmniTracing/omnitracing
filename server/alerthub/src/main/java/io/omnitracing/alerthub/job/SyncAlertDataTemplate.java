package io.omnitracing.alerthub.job;

import io.omnitracing.alerthub.repository.domain.AlertEventPO;
import io.omnitracing.alerthub.repository.domain.AlertHisEventPO;
import io.omnitracing.alerthub.repository.domain.HisAlertPO;
import io.omnitracing.alerthub.repository.domain.HisIncidentPO;
import io.omnitracing.alerthub.repository.domain.HisIncidentRespondersPO;
import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * @date 2026/5/12
 * @description 通用同步任务模板
 */
@Slf4j
@Builder
public class SyncAlertDataTemplate<T> {

    private Consumer<T> kafkaSender;
    private Consumer<Long> syncOffsetRecorder;
    private String taskName;
    private Long startId = 0L;
    private Long endId = 0L;
    private Integer maxTurn;

    private static final long SLEEP_INTERVAL_MS = 100;

    /**
     * 通用同步任务模板
     *
     * @param dataFetcher 需要同步的历史记录
     */
    public void sync(BiFunction<Long, Long, List> dataFetcher) {

        log.info("start sync {}", taskName);
        //避免出现死循环
        int roundTimes = 0;
        try {

            for (; roundTimes < maxTurn; roundTimes++) {

                //循环，分批读取历史数据
                List<T> records = dataFetcher.apply(startId, endId);
                if (records.isEmpty()) {
                    break;
                }

                // 发送到Kafka
                for (T record : records) {
                    kafkaSender.accept(record);
                }

                // 更新最后一个ID
                startId = getRecordId(records.get(records.size() - 1));

                // 记录同步位点
                if (syncOffsetRecorder != null) {
                    syncOffsetRecorder.accept(startId);
                }

                log.info("[{}] query startId:{},size:{}", taskName, startId, records.size());

                TimeUnit.MILLISECONDS.sleep(SLEEP_INTERVAL_MS);
            }
        } catch (Exception e) {
            log.error("{} sync error,", taskName, e);
        }
        log.info("finish sync {},roundTimes:{}", taskName, roundTimes);
    }

    /**
     * 获取记录的ID（泛型支持）
     */
    private <T> Long getRecordId(T record) {
        if (record instanceof HisIncidentPO) {
            return ((HisIncidentPO) record).getId();
        } else if (record instanceof HisIncidentRespondersPO) {
            return ((HisIncidentRespondersPO) record).getId();
        } else if (record instanceof HubOperateAuditPO) {
            return ((HubOperateAuditPO) record).getId();
        } else if (record instanceof AlertEventPO) {
            return ((AlertEventPO) record).getId();
        } else if (record instanceof HisAlertPO) {
            return ((HisAlertPO) record).getId();
        } else if (record instanceof AlertHisEventPO) {
            return ((AlertHisEventPO) record).getId();
        }
        throw new IllegalArgumentException("Unsupported record type: " + record.getClass().getSimpleName());
    }

}
