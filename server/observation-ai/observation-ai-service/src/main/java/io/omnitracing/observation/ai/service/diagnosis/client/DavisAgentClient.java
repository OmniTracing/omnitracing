package io.omnitracing.observation.ai.service.diagnosis.client;

import io.omnitracing.common.util.JsonUtils;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.dto.chat.KnotSseEventObj;
import io.omnitracing.observation.ai.facade.enums.ConversationType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * AG-UI SSE client for OmniTracing {@code davis-agent} ({@code ai/davis-agent}).
 *
 * <p>Activated when {@code diagnosis.agent.provider=davis}. Streams structured AG-UI events
 * ({@code RUN_STARTED}, {@code TOOL_CALL_*}, {@code TEXT_MESSAGE_*}, {@code RUN_FINISHED})
 * and persists the event transcript into {@code obs_ai_diagnosis_conversation} so multi-turn
 * chat sessions reuse the same {@code aiConversationId} across turns.</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "diagnosis.agent.provider", havingValue = "davis")
public class DavisAgentClient implements DiagnosisAgentClient {

    static final String CHAT_PATH = "/api/v1/agui/chat";
    static final String CANCEL_PATH = "/api/v1/agui/cancel";
    private static final String DEFAULT_ENDPOINT = "http://davis-agent:8090";

    private final DiagnosisAppConfig config;
    private final WebClient.Builder webClientBuilder;
    private final DiagnosisConversationService conversationService;
    private final ConcurrentMap<String, Disposable> activeStreams = new ConcurrentHashMap<>();

    @Autowired
    public DavisAgentClient(DiagnosisAppConfig config, DiagnosisConversationService conversationService) {
        this(config, WebClient.builder(), conversationService);
    }

    DavisAgentClient(
            DiagnosisAppConfig config,
            WebClient.Builder webClientBuilder,
            DiagnosisConversationService conversationService) {
        this.config = config;
        this.webClientBuilder = webClientBuilder;
        this.conversationService = conversationService;
    }

    @Override
    public ConversationContext newConversation(String agentId) {
        return ConversationContext.builder()
                .conversationId(UUID.randomUUID().toString())
                .agentId(agentId)
                .model(config.getAgentDefaultModel())
                .newSession(true)
                .build();
    }

    @Override
    public ConversationContext resumeConversation(String agentId, String conversationId) {
        return ConversationContext.builder()
                .conversationId(conversationId)
                .agentId(agentId)
                .model(config.getAgentDefaultModel())
                .newSession(false)
                .build();
    }

    @Override
    public void clearConversation(ConversationContext ctx) {
        if (ctx == null) {
            return;
        }
        ctx.setConversationId(UUID.randomUUID().toString());
        ctx.setNewSession(true);
        ctx.setChatMode(null);
        ctx.setMessageId(null);
    }

    @Override
    public void chat(ConversationContext ctx, String message, AgentStreamHandler handler) {
        String convId = StringUtils.hasText(ctx.getConversationId())
                ? ctx.getConversationId()
                : UUID.randomUUID().toString();
        ctx.setConversationId(convId);

        WebClient client = webClientBuilder.baseUrl(resolveEndpoint()).build();
        Map<String, Object> payload = buildRequestPayload(ctx, message);
        List<KnotSseEventObj> recordedEvents = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch done = new CountDownLatch(1);

        Flux<ServerSentEvent<String>> stream = openSseStream(client, payload);
        Disposable disposable = stream.subscribe(
                sse -> handleSseChunk(sse, ctx, handler, recordedEvents),
                err -> handleStreamError(convId, err, handler, done),
                () -> handleStreamComplete(ctx, recordedEvents, done)
        );
        activeStreams.put(convId, disposable);
        awaitStream(convId, done, disposable, handler);
    }

    @Override
    public void cancel(ConversationContext ctx) {
        if (ctx == null || !StringUtils.hasText(ctx.getConversationId())) {
            return;
        }
        String convId = ctx.getConversationId();
        Disposable disposable = activeStreams.remove(convId);
        if (disposable != null && !disposable.isDisposed()) {
            disposable.dispose();
        }
        sendRemoteCancelBestEffort(convId);
    }

    Map<String, Object> buildRequestPayload(ConversationContext ctx, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("conversationId", ctx.getConversationId());
        body.put("userId", StringUtils.hasText(ctx.getChatUser()) ? ctx.getChatUser() : "omnitracing");
        body.put("message", message == null ? "" : message);
        body.put("newSession", ctx.isNewSession());
        if (StringUtils.hasText(ctx.getModel())) {
            body.put("model", ctx.getModel());
        }
        attachExtraContext(body, ctx);
        return body;
    }

    private void attachExtraContext(Map<String, Object> body, ConversationContext ctx) {
        ChatExtra extra = ctx.getChatExtra();
        if (extra == null) {
            return;
        }
        if (StringUtils.hasText(extra.getBackgroundKnowledge())) {
            body.put("backgroundKnowledge", extra.getBackgroundKnowledge());
        }
        if (extra.getPageContext() != null && !extra.getPageContext().isEmpty()) {
            body.put("pageContext", extra.getPageContext());
        }
    }

    private Flux<ServerSentEvent<String>> openSseStream(WebClient client, Map<String, Object> payload) {
        WebClient.RequestBodySpec spec = client.post()
                .uri(CHAT_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM);
        if (StringUtils.hasText(config.getAgentToken())) {
            spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + config.getAgentToken().trim());
        }
        return spec.bodyValue(payload)
                .retrieve()
                .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {
                });
    }

    private void handleSseChunk(
            ServerSentEvent<String> sse,
            ConversationContext ctx,
            AgentStreamHandler handler,
            List<KnotSseEventObj> recordedEvents) {
        String data = sse == null || sse.data() == null ? "" : sse.data().trim();
        if (data.isEmpty() || "[DONE]".equals(data)) {
            return;
        }
        KnotSseEventObj eventObj = JsonUtils.toObject(data, KnotSseEventObj.class);
        if (eventObj == null || !StringUtils.hasText(eventObj.getType())) {
            return;
        }
        captureMessageId(ctx, eventObj);
        recordedEvents.add(eventObj);
        dispatchToHandler(eventObj, handler);
    }

    private void captureMessageId(ConversationContext ctx, KnotSseEventObj eventObj) {
        if (StringUtils.hasText(eventObj.getMessageId())) {
            ctx.setMessageId(eventObj.getMessageId());
        }
        Map<String, Object> raw = eventObj.getRawEvent();
        if (raw != null && raw.get("message_id") != null) {
            ctx.setMessageId(String.valueOf(raw.get("message_id")));
        }
    }

    private void dispatchToHandler(KnotSseEventObj eventObj, AgentStreamHandler handler) {
        String type = eventObj.getType();
        if ("RUN_STARTED".equals(type)) {
            handler.onStart(eventObj);
            handler.onEventCallBack(eventObj);
            return;
        }
        if ("RUN_FINISHED".equals(type)) {
            handler.onComplete(eventObj);
            return;
        }
        if ("RUN_ERROR".equals(type)) {
            String errMsg = StringUtils.hasText(eventObj.getDelta()) ? eventObj.getDelta() : "davis-agent run error";
            handler.onError(new IllegalStateException(errMsg));
            return;
        }
        handler.onEventCallBack(eventObj);
    }

    private void handleStreamError(String convId, Throwable err, AgentStreamHandler handler, CountDownLatch done) {
        activeStreams.remove(convId);
        log.warn("[davis-client] SSE stream failed, convId={}", convId, err);
        handler.onError(err);
        done.countDown();
    }

    private void handleStreamComplete(
            ConversationContext ctx,
            List<KnotSseEventObj> recordedEvents,
            CountDownLatch done) {
        activeStreams.remove(ctx.getConversationId());
        persistConversationBestEffort(ctx, recordedEvents);
        ctx.setNewSession(false);
        done.countDown();
    }

    private void persistConversationBestEffort(ConversationContext ctx, List<KnotSseEventObj> events) {
        if (conversationService == null || events.isEmpty()) {
            return;
        }
        try {
            ConversationType type = isTeamUser(ctx.getChatUser())
                    ? ConversationType.TEAM
                    : ConversationType.PERSONAL;
            conversationService.saveConversation(
                    JsonUtils.toString(events),
                    ctx.getMessageId(),
                    ctx.getConversationId(),
                    ctx.getChatUser(),
                    type);
        } catch (Exception ex) {
            log.warn("[davis-client] saveConversation failed, convId={}", ctx.getConversationId(), ex);
        }
    }

    private boolean isTeamUser(String chatUser) {
        return StringUtils.hasText(config.getAgentTeamUser())
                && config.getAgentTeamUser().equals(chatUser);
    }

    private void awaitStream(String convId, CountDownLatch done, Disposable disposable, AgentStreamHandler handler) {
        int timeoutSec = config.getAgentTimeout() != null && config.getAgentTimeout() > 0
                ? config.getAgentTimeout()
                : 300;
        try {
            if (!done.await(Duration.ofSeconds(timeoutSec).toMillis(), TimeUnit.MILLISECONDS)) {
                activeStreams.remove(convId);
                disposable.dispose();
                handler.onError(new IllegalStateException("davis-agent stream timed out after " + timeoutSec + "s"));
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            activeStreams.remove(convId);
            disposable.dispose();
            handler.onError(ex);
        }
    }

    private void sendRemoteCancelBestEffort(String convId) {
        try {
            WebClient client = webClientBuilder.baseUrl(resolveEndpoint()).build();
            client.post()
                    .uri(CANCEL_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Collections.singletonMap("conversationId", convId))
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(3))
                    .subscribe(
                            ignored -> log.debug("[davis-client] remote cancel ack, convId={}", convId),
                            err -> log.debug("[davis-client] remote cancel ignored, convId={}: {}", convId, err.getMessage())
                    );
        } catch (Exception ex) {
            log.debug("[davis-client] remote cancel skipped: {}", ex.getMessage());
        }
    }

    private String resolveEndpoint() {
        if (StringUtils.hasText(config.getAgentEndpoint())) {
            return config.getAgentEndpoint().trim();
        }
        return DEFAULT_ENDPOINT;
    }
}
