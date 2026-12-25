package io.omnitracing.observation.ai.controller;

import io.omnitracing.common.base.response.BaseResponse;
import io.omnitracing.observation.ai.config.OpenTelemetryConstants;
import io.omnitracing.observation.ai.facade.dto.AlertSourceMeta;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.facade.enums.AlertEntryEnum;
import io.omnitracing.observation.ai.handler.chain.HandlerChain;
import io.omnitracing.observation.ai.handler.context.AnalysisContext;
import io.omnitracing.observation.ai.utils.AssertUtils;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.LongCounter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

/**
 * Webhook 入口:{@code POST /api/v1/webhook/alerts}。
 *
 * @since M1.3 (Story 135358488 模块 C)
 */
@Slf4j
@RestController
@RequestMapping("/webhook")
public class WebhookAlertController {

    @Resource
    private HandlerChain handlerChain;

    @Resource(name = "agentEventCounter")
    private LongCounter agentEventCounter;

    @PostMapping(value = "/alerts", consumes = "application/json", produces = "application/json")
    public BaseResponse<Boolean> ingest(
            @RequestBody IncidentAnalysisDTO incidentAnalysisDTO,
            @RequestHeader(value = "X-Source", required = false) String headerSource) {

        recordRequestIn("webhook");

        String source = headerSource;
        AssertUtils.notNull(source,"source为空");
        AssertUtils.notNull(incidentAnalysisDTO,"incidentAnalysisDTO为空");

        AlertSourceMeta meta = AlertSourceMeta.builder()
                .entry(AlertEntryEnum.WEBHOOK.getCode())
                .source(source)
                .receivedAt(System.currentTimeMillis())
                .build();

        AnalysisContext ctx = AnalysisContext.builder()
                .incidentAnalysisDTO(incidentAnalysisDTO)
                .sourceMeta(meta)
                .build();
        handlerChain.execute(ctx);
        return BaseResponse.build(true);
    }

    /** 记录入口请求次数，埋点失败不影响接口主流程。 */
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