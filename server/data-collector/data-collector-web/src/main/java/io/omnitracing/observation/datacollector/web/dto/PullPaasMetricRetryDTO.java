package io.omnitracing.observation.datacollector.web.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.Date;

/**
 * @create 2025/4/23 16:20
 */
@Data
@Accessors(chain = true)
public class PullPaasMetricRetryDTO implements Serializable {

    /**
     * 分片索引
     */
    private int shardIndex;

    /**
     * 分片总数
     */
    private int shardTotal;

    /**
     * 任务id
     */
    private long taskId;

    /**
     * 开始时间
     */
    private Date startTime;

    /**
     * 结束时间
     */
    private Date endTime;
}
