package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.async.event.WechatRobotCallbackEvent;
import io.omnitracing.alerthub.client.ai.dto.AnalysisSummaryRespDTO;

/**
 * @date 2026/5/25
 * @description ai分析服务
 */
public interface AiAnalysisService {

    /**
     * 发送ai分析链接
     *
     * @param wechatRobotCallbackEvent 企微机器人回调事件
     */
    void sendAiAnalysisLink(WechatRobotCallbackEvent wechatRobotCallbackEvent);

    /**
     * 获取AI诊断报告
     *
     * @param incidentId 故障id
     * @return AI诊断报告文本
     */
    AnalysisSummaryRespDTO getAnalysisSummary(String incidentId);
}
