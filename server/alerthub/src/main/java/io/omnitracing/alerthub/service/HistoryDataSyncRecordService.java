package io.omnitracing.alerthub.service;

/**
 * @date 2026/5/19
 * @description
 */
public interface HistoryDataSyncRecordService {

    /**
     * 记录同步位点
     * @param taskName 任务名称
     * @param lastSyncOffset 上一次同步的位点
     */
    void recordSyncOffset(String taskName, Long lastSyncOffset);

    /**
     * 获取最后一次同步位点
     * @param taskName 任务名称
     * @return 最后一次同步位点，如果没有记录则返回null
     */
    Long getLastSyncOffset(String taskName);
}
