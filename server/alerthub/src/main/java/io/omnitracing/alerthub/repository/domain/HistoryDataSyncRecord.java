package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * @date 2026/5/19
 * @description 历史数据归档同步记录
 */
@Data
@TableName("hub_his_data_sync_record")
public class HistoryDataSyncRecord extends BaseEntity{
    
    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 任务名称
     */
    private String taskName;

    /**
     * 同步时间
     */
    private String syncTime;

    /**
     * 上一次同步的位点
     */
    private Long lastSyncOffset;

}
