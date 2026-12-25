package io.omnitracing.observation.ai.service.diagnosis.client.handler;

import io.omnitracing.common.util.JsonUtils;
import io.omnitracing.observation.ai.dto.chat.KnotSseEventObj;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.enums.AnalysisStatusEnum;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.StructuredConclusionService;
import io.omnitracing.observation.ai.service.diagnosis.client.RedisStreamPublisher;
import io.omnitracing.observation.ai.service.diagnosis.client.handler.abst.AbstractAgentStreamHandler;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;

/**
 * @date 2026/8/4
 * @description kafka消费下游对接 agent 回调处理
 */
@Slf4j
@Setter
public class KafkaConsumeAgentStreamHandler extends AbstractAgentStreamHandler {

    private AiIncidentAnalysisRecordService aiIncidentAnalysisRecordService;

    private RedisStreamPublisher redisStreamPublisher;

    private StructuredConclusionService structuredConclusionService;

    @Override
    protected void doOnStart(KnotSseEventObj knotSseEventObj) {
        String aiConversationId = ctx.getConversationId();
        log.info("agent onStart, aiConversationId={}", aiConversationId);
        aiIncidentAnalysisRecordService.updateStatusToRunning(aiConversationId);
    }

    @Override
    protected void doOnEventCallBack(KnotSseEventObj knotSseEventObj) {
        if (sseEventObjs.size() % 200 == 0) {
            log.info("agent onEventCallBack, aiConversationId={}, size={}", ctx.getConversationId(), sseEventObjs.size());
        }
        redisStreamPublisher.publish(String.valueOf(ctx.getConversationId()), JsonUtils.toString(knotSseEventObj));
    }

    @Override
    protected void doOnComplete(KnotSseEventObj knotSseEventObj) {
        String aiConversationId = ctx.getConversationId();
        log.info("agent onComplete, aiConversationId={}", aiConversationId);

        //预缓存到redis中，后续有用户查询可以直接拉取
        redisStreamPublisher.publish(aiConversationId, JsonUtils.toString(knotSseEventObj));
        redisStreamPublisher.publish(aiConversationId, AnalysisStatusEnum.DONE.getCode());

        boolean summaryUpdated = aiIncidentAnalysisRecordService.updateAnalysisSummary(aiConversationId, extractTextContent());
        aiIncidentAnalysisRecordService.updateStatusToFinish(aiConversationId, getLastRemoteMessageId());
        if (summaryUpdated && isDiagnosisDone(aiConversationId)) {
            structuredConclusionService.triggerAsync(aiConversationId);
        }
    }

    @Override
    protected void doOnError(Throwable error) {
        aiIncidentAnalysisRecordService.updateStatusToFailed(ctx.getConversationId());
        redisStreamPublisher.publish(String.valueOf(ctx.getConversationId()), AnalysisStatusEnum.FAILED.getCode());
    }

    private boolean isDiagnosisDone(String aiConversationId) {
        AiIncidentAnalysisRecord record = aiIncidentAnalysisRecordService.getByAiSessionId(aiConversationId);
        return record != null && AnalysisStatusEnum.DONE.getCode().equals(record.getAiAnalysisStatus());
    }

    /**
     * 获取最后的远程消息ID
     */
    private String getLastRemoteMessageId() {
        if (CollectionUtils.isEmpty(sseEventObjs)) {
            return null;
        }
        KnotSseEventObj knotSseEventObj = sseEventObjs.get(sseEventObjs.size() - 1);
        if (knotSseEventObj == null || knotSseEventObj.getRawEvent() == null) {
            return null;
        }
        String remoteMessageId = null;
        Object msgId = knotSseEventObj.getRawEvent().get("message_id");
        if (msgId != null) {
            remoteMessageId = msgId.toString();
        }
        return remoteMessageId;
    }
}