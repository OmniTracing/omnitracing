package io.omnitracing.observation.ai.consumer;

import io.omnitracing.common.util.JsonUtils;
import io.omnitracing.observation.ai.config.OpenTelemetryConstants;
import io.omnitracing.observation.ai.enums.AnalysisStatusEnum;
import io.omnitracing.observation.ai.facade.dto.AlertSourceMeta;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.facade.enums.AlertEntryEnum;
import io.omnitracing.observation.ai.facade.enums.AlertSourceEnum;
import io.omnitracing.observation.ai.handler.chain.HandlerChain;
import io.omnitracing.observation.ai.handler.context.AnalysisContext;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.LongCounter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * AI 分析消费者(统一 Kafka 入口)。
 *
 * @date 2026/6/22
 */
@Component
@Slf4j
public class AiAnalysisConsumer {

    @Resource
    private HandlerChain handlerChain;

    @Resource
    private AiIncidentAnalysisRecordService recordService;

    @Resource(name = "agentEventCounter")
    private LongCounter agentEventCounter;

    @KafkaListener(
            topics = "${diagnosis.kafka.alert-topic:incident-diagnosis-topic}",
            groupId = "${diagnosis.kafka.group-id:tcd-diagnosis-service}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(ConsumerRecord<String, String> record, Acknowledgment ack) {
        AnalysisContext ctx = null;
        try {
            recordRequestIn("kafka");

            log.info("consumer receive value:{}", record.value());
            IncidentAnalysisDTO incidentAnalysisDTO = JsonUtils.toObject(record.value(), IncidentAnalysisDTO.class);

            AlertSourceMeta meta = AlertSourceMeta.builder()
                    .entry(AlertEntryEnum.KAFKA.getCode())
                    .source(AlertSourceEnum.ALERTHUB.getCode())
                    .receivedAt(System.currentTimeMillis())
                    .build();

            ctx = initAnalysisContext(incidentAnalysisDTO, meta);
            handlerChain.execute(ctx);
        } catch (RuntimeException ex) {
            compensateFailure(ctx);
            throw ex;
        } finally {
            ack.acknowledge();
        }
    }

    /** 初始化诊断上下文。 */
    private AnalysisContext initAnalysisContext(IncidentAnalysisDTO incidentAnalysisDTO, AlertSourceMeta meta) {
        return AnalysisContext.builder()
                .incidentAnalysisDTO(incidentAnalysisDTO)
                .sourceMeta(meta)
                .build();
    }

    private void compensateFailure(AnalysisContext ctx) {
        if (ctx == null) {
            return;
        }
        markPendingSessionFailed(ctx);
    }

    private void markPendingSessionFailed(AnalysisContext ctx) {
        if (StringUtils.isBlank(ctx.getAiConversationId())) {
            return;
        }
        try {
            recordService.casUpdateStatus(
                    ctx.getAiConversationId(),
                    AnalysisStatusEnum.PENDING.getCode(),
                    AnalysisStatusEnum.FAILED.getCode(),
                    null,
                    "CHAIN_EXECUTION_FAILED",
                    "responsibility chain execution failed");
        } catch (RuntimeException ex) {
            log.warn("mark pending analysis failed, aiConversationId={}",
                    ctx.getAiConversationId(), ex);
        }
    }

    /** 记录入口请求次数，埋点失败不影响消费主流程。 */
    private void recordRequestIn(String source) {
        try {
            Attributes attributes = Attributes.builder()
                    .put(AttributeKey.stringKey(OpenTelemetryConstants.EVENT), OpenTelemetryConstants.EVENT_REQUEST_IN)
                    .put(AttributeKey.stringKey(OpenTelemetryConstants.SOURCE), source)
                    .build();
            agentEventCounter.add(1, attributes);
        } catch (Exception ex) {
            log.warn("record agent request in metric failed, source={}", source, ex);
        }
    }
}