package io.omnitracing.observation.core.model.trace;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @date 2026/12/1
 * @description llm会话id查询请求
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LLMConversationIdReq {

    /**
     * 游标
     */
    private String cursor;

    /**
     * 结束时间
     */
    private long endTime;

    /**
     * 开始时间
     */
    private long startTime;

    /**
     * 分页大小
     */
    private int limit;

    /**
     * 命名空间
     */
    private String namespace;

    /**
     * 服务名
     */
    private String serviceName;

}
