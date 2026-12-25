package io.omnitracing.alerthub.job;

import io.omnitracing.alerthub.repository.mapper.AlertEventMapper;
import io.omnitracing.alerthub.repository.mapper.HisAlertMapper;
import io.omnitracing.alerthub.repository.mapper.HubOperateAuditMapper;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.service.impl.IncidentRespondersService;
import io.omnitracing.alerthub.service.impl.OperateAuditServiceImpl;
import org.springframework.scheduling.annotation.Scheduled;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Calendar;
import java.util.Date;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * 历史数据定时清理任务
 * 清理 hub_his_alerts、hub_his_alert_events、alert_his_event 三张表中超过指定天数的历史数据
 *
 */
@Slf4j
@Component
public class HistoryDataCleanJob {

    /** Cross-node lock name; must stay stable so replicas agree on the rendezvous key. */
    static final String JOB_NAME = "history-data-clean";

    @Autowired
    private ClusterLockedJobRunner clusterLockedJobRunner;

    /**
     * 任务开关，默认关闭
     */
    @Value("${job.switch.HistoryDataCleanJob:false}")
    private boolean jobSwitchOpen;

    /**
     * 数据保留天数，默认90天（三个月）
     */
    @Value("${job.history.data.clean.retain.days:90}")
    private int retainDays;

    /**
     * 每批次删除的行数，默认1000
     */
    @Value("${job.history.data.clean.batch.size:1000}")
    private int batchSize;

    /**
     * 每次任务执行单表最大删除行数，默认50000，防止任务长时间运行导致事务超时
     */
    @Value("${job.history.data.clean.max.delete.per.table:10000}")
    private int maxDeletePerTable;

    /**
     * 每次任务执行单表最大循环次数，默认10，防止任务长时间运行
     * 未清理完的数据会在下次任务调度时继续清理
     */
    @Value("${job.history.data.clean.max.loop.count:10}")
    private int maxLoopCount;

    @Autowired
    private HisAlertMapper hisAlertMapper;

    @Autowired
    private AlertEventMapper alertEventMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private IncidentService incidentService;

    @Autowired
    private IncidentRespondersService incidentRespondersService;

    @Autowired
    private OperateAuditServiceImpl operateAuditService;

    @Autowired
    private HubOperateAuditMapper hubOperateAuditMapper;

    /**
     * Runs the cleanup once per day across the whole cluster.
     *
     * <p>Guarded by {@link ClusterLockedJobRunner}: with a plain {@code @Scheduled} every
     * replica would run this at 03:00 and delete overlapping row ranges.
     */
    @Scheduled(cron = "0 0 3 * * ?") // 每天 03:00，原 xxl-job scheduleConf
    public void execute() {
        if (!jobSwitchOpen) {
            log.info("HistoryDataCleanJob is closed");
            return;
        }
        clusterLockedJobRunner.run(JOB_NAME, this::doClean);
    }

    private void doClean() {
        log.info("HistoryDataCleanJob start, retainDays={}, batchSize={}, maxDeletePerTable={}, maxLoopCount={}", retainDays, batchSize, maxDeletePerTable, maxLoopCount);

        Date beforeTime = calculateBeforeTime(retainDays);
        log.info("Will clean data before {}", beforeTime);

        // 清理 hub_his_alerts 表
        this.cleanTable("hub_his_alerts", hisAlertMapper::deleteByCreateAtBefore, beforeTime);

        // 清理 alert_his_event 表（使用JDBC）, alert_his_event表其实是n9e项目维护的，这里为了统一管理才写到这里，后面看需要处理
        // alert_his_event表使用first_trigger_time（秒级时间戳）过滤，而非create_at
        this.cleanTableByJdbc("alert_his_event", "first_trigger_time", beforeTime);

        //清理 hub_his_incidents 表
        this.cleanTable("hub_his_incidents", incidentService.getBaseMapper()::deleteByCreateAtBefore, beforeTime);

        //清理 hub_his_incident_responders 表
        this.cleanTable("hub_his_incident_responders", incidentRespondersService.getBaseMapper()::deleteByCreateAtBefore, beforeTime);

        //清理 hub_operate_audit 表（数据量大，使用基于主键ID的优化删除方式）
        this.cleanTableByPrimaryKey("hub_operate_audit",
                hubOperateAuditMapper::selectMaxIdByCreateAtBefore,
                hubOperateAuditMapper::deleteByIdBefore,
                beforeTime);

        // 清理 hub_his_alert_events 表（数据量大，使用基于主键ID的优化删除方式）
        this.cleanTableByPrimaryKey("hub_his_alert_events",
                alertEventMapper::selectMaxIdByCreateAtBefore,
                alertEventMapper::deleteByIdBefore,
                beforeTime);

        log.info("HistoryDataCleanJob finished");
    }


    /**
     * 分批清理指定表的历史数据
     * 每次任务执行有删除总量上限（maxDeletePerTable），避免长时间运行导致事务超时
     * 未清理完的数据会在下次任务调度时继续清理
     *
     * @param tableName  表名（用于日志）
     * @param deleteFunc 批量删除数据的函数
     * @param beforeTime 清理此时间之前的数据
     */
    private void cleanTable(String tableName, BiFunction<Date, Integer, Integer> deleteFunc, Date beforeTime) {
        log.info("{} start cleaning data before {}", tableName, beforeTime);

        long deletedTotal = 0;
        int deleted;
        int loop = 0;
        try {
            while (loop < maxLoopCount) {
                log.info("{} batch deleting data before {}, loop {}/{}", tableName, beforeTime, loop, maxLoopCount);
                deleted = deleteFunc.apply(beforeTime, batchSize);
                deletedTotal += deleted;
                loop++;

                if (deleted <= 0) {
                    // 没有更多数据需要清理，退出循环
                    log.info("{} no more data to clean, exit loop", tableName);
                    break;
                }

                log.info("{} batch deleted {} rows, total deleted {}, loop {}/{}", tableName, deleted, deletedTotal, loop, maxLoopCount);

                // 达到单表最大删除上限，停止本次任务，剩余数据下次调度继续清理
                if (deletedTotal >= maxDeletePerTable) {
                    log.info("{} reached maxDeletePerTable limit ({}), remaining data will be cleaned in next schedule", tableName, maxDeletePerTable);
                    break;
                }
            }
        } catch (Exception e) {
            log.info("{} batch delete error: {}", tableName, e.getMessage(), e);
        }
        log.info("{} clean finished, total deleted {} rows", tableName, deletedTotal);
    }

    /**
     * 使用JDBC分批清理指定表的历史数据
     * 适用于没有对应Mapper的表，直接通过JdbcTemplate执行DELETE
     * 默认使用秒级时间戳字段进行比较
     *
     * @param tableName     表名
     * @param timeFieldName 时间字段名（秒级时间戳）
     * @param beforeTime    清理此时间之前的数据
     */
    private void cleanTableByJdbc(String tableName, String timeFieldName, Date beforeTime) {
        log.info("{} start cleaning data before {} (via JdbcTemplate)", tableName, beforeTime);

        long beforeTimestamp = beforeTime.getTime() / 1000;
        long deletedTotal = 0;
        int loop = 0;
        try {

            while (loop < maxLoopCount) {
                log.info("{} batch deleting data before {} (timestamp={}), loop {}/{}", tableName, beforeTime, beforeTimestamp, loop, maxLoopCount);
                String sql = String.format("DELETE FROM %s WHERE %s < ? order by id asc LIMIT ?", tableName, timeFieldName);
                int deleted = jdbcTemplate.update(sql, beforeTimestamp, batchSize);
                deletedTotal += deleted;
                loop++;

                if (deleted <= 0) {
                    log.info("{} no more data to clean, exit loop", tableName);
                    break;
                }

                log.info("{} batch deleted {} rows, total deleted {}, loop {}/{}", tableName, deleted, deletedTotal, loop, maxLoopCount);

                if (deletedTotal >= maxDeletePerTable) {
                    log.info("{} reached maxDeletePerTable limit ({}), remaining data will be cleaned in next schedule", tableName, maxDeletePerTable);
                    break;
                }
            }
        } catch (Exception e) {
            log.info("{} batch delete error: {}", tableName, e.getMessage(), e);
        }
        log.info("{} clean finished, total deleted {} rows", tableName, deletedTotal);
    }

    /**
     * 计算数据保留的截止时间
     */
    private Date calculateBeforeTime(int days) {
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.DAY_OF_MONTH, -days);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime();
    }

    /**
     * 基于主键ID优化的大表清理方法
     * 适用于数据量大的表，避免直接根据create_at删除导致的全表扫描性能问题
     * 
     * 实现原理：
     * 1. 先根据create_at < beforeTime查询对应的主键ID上限（利用索引）
     * 2. 然后根据 id < maxId 进行分批删除（利用主键索引，性能更优）
     *
     * @param tableName           表名（用于日志）
     * @param selectMaxIdFunc     根据时间查询主键ID上限的函数（接收Date参数，返回Long）
     * @param deleteByIdBeforeFunc 根据主键ID范围删除的函数（接收Long和Integer参数，返回Integer）
     * @param beforeTime          清理此时间之前的数据
     */
    private void cleanTableByPrimaryKey(String tableName, 
                                         Function<Date, Long> selectMaxIdFunc,
                                         BiFunction<Long, Integer, Integer> deleteByIdBeforeFunc,
                                         Date beforeTime) {
        log.info("{} start cleaning data before {} (via primary key optimization)", tableName, beforeTime);

        // 先查询符合条件的主键ID上限
        Long maxId = selectMaxIdFunc.apply(beforeTime);
        if (maxId == null) {
            log.info("{} no data to clean before {}, exit", tableName, beforeTime);
            return;
        }
        
        log.info("{} found max id {} for data before {}, will delete by primary key", tableName, maxId, beforeTime);

        long deletedTotal = 0;
        int deleted;
        int loop = 0;
        try {
            while (loop < maxLoopCount) {
                log.info("{} batch deleting by primary key (id < {}), loop {}/{}", tableName, maxId, loop, maxLoopCount);
                deleted = deleteByIdBeforeFunc.apply(maxId, batchSize);
                deletedTotal += deleted;
                loop++;

                if (deleted <= 0) {
                    // 没有更多数据需要清理，退出循环
                    log.info("{} no more data to clean, exit loop", tableName);
                    break;
                }

                log.info("{} batch deleted {} rows, total deleted {}, loop {}/{}", tableName, deleted, deletedTotal, loop, maxLoopCount);

                // 达到单表最大删除上限，停止本次任务，剩余数据下次调度继续清理
                if (deletedTotal >= maxDeletePerTable) {
                    log.info("{} reached maxDeletePerTable limit ({}), remaining data will be cleaned in next schedule", tableName, maxDeletePerTable);
                    break;
                }
            }
        } catch (Exception e) {
            log.info("{} batch delete error: {}", tableName, e.getMessage(), e);
        }
        log.info("{} clean finished, total deleted {} rows", tableName, deletedTotal);
    }


}
