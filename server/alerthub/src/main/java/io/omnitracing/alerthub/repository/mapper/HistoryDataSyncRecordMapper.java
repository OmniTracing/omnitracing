package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.HistoryDataSyncRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * @date 2026/5/19
 * @description 历史同步记录表
 */
@Mapper
public interface HistoryDataSyncRecordMapper extends BaseMapper<HistoryDataSyncRecord> {
}
