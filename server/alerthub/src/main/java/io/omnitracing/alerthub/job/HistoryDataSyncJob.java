package io.omnitracing.alerthub.job;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.common.constants.HistoryDataConstants;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.HistoryDataSyncRecordService;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.service.impl.AlertEventServiceImpl;
import io.omnitracing.alerthub.service.impl.AlertHisEventServiceImpl;
import io.omnitracing.alerthub.service.impl.AlertService;
import io.omnitracing.alerthub.service.impl.IncidentRespondersService;
import io.omnitracing.alerthub.service.impl.OperateAuditServiceImpl;
import org.springframework.scheduling.annotation.Scheduled;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.BiFunction;

/**
 * @date 2026/5/12
 * @description 历史数据同步任务
 */
@Slf4j
@Component
public class HistoryDataSyncJob {

    /** Cross-node lock name; must stay stable so replicas agree on the rendezvous key. */
    static final String JOB_NAME = "history-data-sync";

    @Autowired
    private ClusterLockedJobRunner clusterLockedJobRunner;

    /**
     * 任务开关，默认关闭
     */
    @Value("${job.switch.HistoryDataSyncJob:false}")
    private boolean jobSwitchOpen;

    @Autowired
    private IncidentService incidentService;

    @Autowired
    private IncidentRespondersService incidentRespondersService;

    @Autowired
    private OperateAuditServiceImpl operateAuditService;

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;
    
    @Autowired
    private HistoryDataSyncRecordService historyDataSyncRecordService;

    @Autowired
    private AlertEventServiceImpl alertEventService;

    @Autowired
    private AlertService alertService;

    @Autowired
    private AlertHisEventServiceImpl alertHisEventService;

    private final int batchSize = 2000;


    /**
     * Runs the history sync once per day across the whole cluster.
     *
     * <p>Guarded by {@link ClusterLockedJobRunner}: a plain {@code @Scheduled} would fire on
     * every replica, and because the sync advances a per-task offset
     * ({@code getLastSyncOffset}) two concurrent runs would read the same window and
     * double-publish it to Kafka.
     */
    //全量+增量同步逻辑
    @Scheduled(cron = "0 0 1 * * ?") // 每天 01:00，原 xxl-job scheduleConf
    public void doDataSync() {
        if (!jobSwitchOpen) {
            log.info("HistoryDataSyncJob is closed");
            return;
        }
        clusterLockedJobRunner.run(JOB_NAME, this::doSync);
    }

    private void doSync() {
        log.info("开始执行同步任务");
        int dayGap = apolloApplicationConfig.getSyncDayGap();

        // 历史故障归档同步 (hub_his_incidents)
        Long startId = historyDataSyncRecordService.getLastSyncOffset(HistoryDataConstants.SYNC_HIS_INCIDENT_TASK);
        Long maxIncidentId = incidentService.getMaxIdBeforeDayGap(dayGap);
        this.executeSyncTask(HistoryDataConstants.SYNC_HIS_INCIDENT_TASK,
                apolloApplicationConfig.getSyncHubIncidentTopic(),
                startId,
                maxIncidentId,
                (lastId, maxId) -> incidentService.listBetweenId(lastId, maxId, batchSize));

        // 告警通知人任务同步 (hub_his_incident_responders)
        Long startResponderId = historyDataSyncRecordService.getLastSyncOffset(HistoryDataConstants.SYNC_HIS_RESPONDER_TASK);
        Long maxResponderId = incidentRespondersService.getMaxIdBeforeDayGap(dayGap);
        this.executeSyncTask(HistoryDataConstants.SYNC_HIS_RESPONDER_TASK,
                apolloApplicationConfig.getSyncHubIncidentResponseTopic(),
                startResponderId,
                maxResponderId,
                (lastId, maxId) -> incidentRespondersService.listBetweenId(lastId, maxId, batchSize));

        // 历史审计记录同步 (hub_operate_audit)
        Long startAuditId = historyDataSyncRecordService.getLastSyncOffset(HistoryDataConstants.SYNC_HIS_AUDIT_TASK);
        Long maxAuditId = operateAuditService.getMaxIdBeforeDayGap(dayGap);
        this.executeSyncTask(HistoryDataConstants.SYNC_HIS_AUDIT_TASK,
                apolloApplicationConfig.getSyncHubAuditTopic(),
                startAuditId,
                maxAuditId,
                (lastId, maxId) -> operateAuditService.listBetweenId(lastId, maxId, batchSize));

        // 历史告警事件增量同步（hub_his_alert_events）
        Long startAlertEventId = historyDataSyncRecordService.getLastSyncOffset(HistoryDataConstants.SYNC_HIS_ALERT_EVENT_TASK);
        Long maxAlertEventId = alertEventService.getMaxIdBeforeDayGap(dayGap);
        this.executeSyncTask(HistoryDataConstants.SYNC_HIS_ALERT_EVENT_TASK,
                apolloApplicationConfig.getSyncHubAlertEventTopic(),
                startAlertEventId,
                maxAlertEventId,
                (lastId, maxId) -> alertEventService.listBetweenId(lastId, maxId, batchSize));

        // 历史告警增量同步（hub_his_alerts）
        Long startAlertId = historyDataSyncRecordService.getLastSyncOffset(HistoryDataConstants.SYNC_HIS_ALERT_TASK);
        Long maxAlertId = alertService.getMaxIdBeforeDayGap(dayGap);
        this.executeSyncTask(HistoryDataConstants.SYNC_HIS_ALERT_TASK,
                apolloApplicationConfig.getSyncHubAlertTopic(),
                startAlertId,
                maxAlertId,
                (lastId, maxId) -> alertService.listBetweenId(lastId, maxId, batchSize));

        // n9e告警事件增量同步（alert_his_event）
        Long startAlertHisEventId = historyDataSyncRecordService.getLastSyncOffset(HistoryDataConstants.SYNC_ALERT_HIS_EVENT_TASK);
        Long maxAlertHisEventId = alertHisEventService.getMaxIdBeforeDayGap(dayGap);
        this.executeSyncTask(HistoryDataConstants.SYNC_ALERT_HIS_EVENT_TASK,
                apolloApplicationConfig.getSyncAlertHisEventTopic(),
                startAlertHisEventId,
                maxAlertHisEventId,
                (lastId, maxId) -> alertHisEventService.listBetweenId(lastId, maxId, batchSize));

        log.info("同步任务执行完成");
    }

    private void executeSyncTask(String taskName, String syncTopic, Long startId,Long endId, BiFunction<Long, Long, List> dataFetcher) {
        SyncAlertDataTemplate template = SyncAlertDataTemplate.builder()
                .taskName(taskName)
                //避免任务出现异常，控制最大同步批次
                .maxTurn(apolloApplicationConfig.getMaxTurn())
                .endId(endId)
                .startId(startId)
                //发送同步topic
                .kafkaSender(record -> kafkaTemplate.send(syncTopic, JSON.toJSONString(record)))
                //记录同步位点
                .syncOffsetRecorder(lastSyncOffset -> historyDataSyncRecordService.recordSyncOffset(taskName, lastSyncOffset))
                .build();

        template.sync((lastId, maxId) -> dataFetcher.apply((Long) lastId, (Long) maxId));
    }
}
