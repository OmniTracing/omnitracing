package io.omnitracing.observation.ai.vo;

import io.omnitracing.observation.ai.enums.AnalysisStatusEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 分析状态查询响应 VO
 * 前端根据 actionType 决定后续行为：
 * <ul>
 *   <li>VIEW_RESULT → DONE 状态，调消息查询接口获取 message_record</li>
 *   <li>WATCH_STREAM → PENDING/RUNNING 状态，建立 SSE 连接观看实时分析</li>
 *   <li>NEW_CHAT → 其他终态（FAILED/CANCELLED/LIMITED/SKIPPED/DEGRADED），前端发起新会话，用户自行提问，不走 Kafka 链路</li>
 * </ul>
 *
 * @date 2026/7/6
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AnalysisStatusVO {

    /** 故障ID */
    private String incidentId;

    /** 前端动作分流：VIEW_RESULT / WATCH_STREAM / NEW_CHAT */
    private String actionType;

    /**
     * 会话ID
     */
    private String conversationId;

}