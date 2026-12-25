package io.omnitracing.observation.observequeryservice.tool.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 标准时间范围模型（秒级 Unix 时间戳）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TimeRange {

    /**
     * 起始时间（秒级时间戳）
     */
    private Long startTime;

    /**
     * 结束时间（秒级时间戳）
     */
    private Long endTime;

    /**
     * 获取时间跨度（秒）
     */
    public long getDurationSeconds() {
        if (startTime == null || endTime == null) {
            return 0L;
        }
        return endTime - startTime;
    }
}
