package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import io.omnitracing.alerthub.repository.domain.HistoryDataSyncRecord;
import io.omnitracing.alerthub.repository.mapper.HistoryDataSyncRecordMapper;
import io.omnitracing.alerthub.service.HistoryDataSyncRecordService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * @date 2026/5/19
 * @description 历史数据同步记录服务实现
 */
@Service
public class HistoryDataSyncRecordServiceImpl implements HistoryDataSyncRecordService {
    
    @Autowired
    private HistoryDataSyncRecordMapper historyDataSyncRecordMapper;

    private static final String DATE_FORMAT_PATTERN = "yyyy-MM-dd HH:mm:ss";
    
    @Override
    public void recordSyncOffset(String taskName, Long lastSyncOffset) {
        String syncTime = new SimpleDateFormat(DATE_FORMAT_PATTERN).format(new Date());
        
        QueryWrapper<HistoryDataSyncRecord> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("task_name", taskName);

        HistoryDataSyncRecord existingRecord = historyDataSyncRecordMapper.selectOne(queryWrapper);

        if (existingRecord != null) {
            // 更新现有记录
            UpdateWrapper<HistoryDataSyncRecord> updateWrapper = new UpdateWrapper<>();
            updateWrapper.eq("id", existingRecord.getId());
            updateWrapper.set("last_sync_offset", lastSyncOffset);
            updateWrapper.set("sync_time", syncTime);
            historyDataSyncRecordMapper.update(null, updateWrapper);
        } else {
            // 插入新记录
            HistoryDataSyncRecord record = new HistoryDataSyncRecord();
            record.setTaskName(taskName);
            record.setSyncTime(syncTime);
            record.setLastSyncOffset(lastSyncOffset);
            historyDataSyncRecordMapper.insert(record);
        }
    }

    @Override
    public Long getLastSyncOffset(String taskName) {
        QueryWrapper<HistoryDataSyncRecord> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("task_name", taskName);
        queryWrapper.orderByDesc("sync_time");
        queryWrapper.last("LIMIT 1");

        HistoryDataSyncRecord record = historyDataSyncRecordMapper.selectOne(queryWrapper);
        //没有记录，返回0，代表需要从0开始进行同步
        return record != null ? record.getLastSyncOffset() : 0L;
    }
}