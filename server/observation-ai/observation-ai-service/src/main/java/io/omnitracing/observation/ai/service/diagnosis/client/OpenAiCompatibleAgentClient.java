package io.omnitracing.observation.ai.service.diagnosis.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.dto.chat.KnotSseEventObj;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * OpenAI-compatible SSE client implementing {@link DiagnosisAgentClient}.
 *
 * <p>Activated by default ({@code diagnosis.agent.provider=openai}). Calls
 * {@code POST /v1/chat/completions} with {@code stream=true}. When no API key or endpoint
 * is configured, emits a clear diagnostic notice instead of throwing so demo deployments
 * stay healthy without external LLM credentials.</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "diagnosis.agent.provider", havingValue = "openai", matchIfMissing = true)
public class OpenAiCompatibleAgentClient implements DiagnosisAgentClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String COMPLETIONS_PATH = "/v1/chat/completions";

    private final DiagnosisAppConfig config;
    private final WebClient.Builder webClientBuilder;
    private final ConcurrentMap<String, Disposable> activeStreams = new ConcurrentHashMap<>();

    @Autowired
    public OpenAiCompatibleAgentClient(DiagnosisAppConfig config) {
        this(config, WebClient.builder());
    }

    OpenAiCompatibleAgentClient(DiagnosisAppConfig config, WebClient.Builder webClientBuilder) {
        this.config = config;
        this.webClientBuilder = webClientBuilder;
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
        if (!StringUtils.hasText(config.getAgentEndpoint()) || !StringUtils.hasText(config.getAgentToken())) {
            emitUnconfiguredNotice(ctx, handler);
            return;
        }
        String convId = ctx.getConversationId();
        StreamSession session = StreamSession.create(convId);
        Map<String, Object> payload = buildRequestBody(ctx, message);
        WebClient client = webClientBuilder.baseUrl(config.getAgentEndpoint().trim()).build();
        AtomicInteger offset = new AtomicInteger(0);
        CountDownLatch done = new CountDownLatch(1);
        emitRunStarted(session, handler);

        Flux<ServerSentEvent<String>> stream = client.post()
                .uri(COMPLETIONS_PATH)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + config.getAgentToken().trim())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(payload)
                .retrieve()
                .bodyToFlux(new org.springframework.core.ParameterizedTypeReference<ServerSentEvent<String>>() {
                });

        Disposable disposable = stream.subscribe(
                sse -> handleSseEvent(sse, session, offset, handler),
                err -> {
                    activeStreams.remove(convId);
                    log.warn("openai-compat stream failed, convId={}", convId, err);
                    handler.onError(err);
                    done.countDown();
                },
                () -> {
                    activeStreams.remove(convId);
                    emitRunFinished(session, offset.incrementAndGet(), handler);
                    done.countDown();
                }
        );
        activeStreams.put(convId, disposable);
        awaitCompletion(convId, done, disposable, handler);
    }

    @Override
    public void cancel(ConversationContext ctx) {
        if (ctx == null || ctx.getConversationId() == null) {
            return;
        }
        Disposable disposable = activeStreams.remove(ctx.getConversationId());
        if (disposable != null && !disposable.isDisposed()) {
            disposable.dispose();
        }
    }

    Map<String, Object> buildRequestBody(ConversationContext ctx, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", StringUtils.hasText(ctx.getModel()) ? ctx.getModel() : config.getAgentDefaultModel());
        body.put("stream", true);
        if (ctx.getTemperature() != null) {
            body.put("temperature", ctx.getTemperature());
        }
        body.put("messages", List.of(Map.of("role", "user", "content", message == null ? "" : message)));
        return body;
    }

    static String extractDeltaContent(String data) {
        if (!StringUtils.hasText(data) || "[DONE]".equals(data.trim())) {
            return null;
        }
        try {
            JsonNode root = MAPPER.readTree(data);
            JsonNode content = root.path("choices").path(0).path("delta").path("content");
            return content.isTextual() ? content.asText() : null;
        } catch (Exception ex) {
            log.debug("ignoring non-JSON SSE chunk: {}", ex.getMessage());
            return null;
        }
    }

    private void handleSseEvent(
            ServerSentEvent<String> sse,
            StreamSession session,
            AtomicInteger offset,
            AgentStreamHandler handler) {
        String delta = extractDeltaContent(sse.data());
        if (delta != null && !delta.isEmpty()) {
            handler.onEventCallBack(buildAguiEvent("TEXT_MESSAGE_CONTENT", session, offset.incrementAndGet(), delta));
        }
    }

    private void emitUnconfiguredNotice(ConversationContext ctx, AgentStreamHandler handler) {
        String convId = ctx == null ? UUID.randomUUID().toString() : ctx.getConversationId();
        StreamSession session = StreamSession.create(convId);
        String notice = "AI diagnosis provider is running in open-source mode without an LLM endpoint/API key configured.\n\n"
                + "请在 Helm 配置中设置 `observation-ai` 的 `DIAGNOSIS_AGENT_ENDPOINT` 与 `DIAGNOSIS_AGENT_TOKEN`（兼容 OpenAI Chat Completions 协议）以启用实时 AI 故障诊断与多轮问答。";
        log.info("openai-compat skipped for convId={}: endpoint or token not set", convId);
        emitRunStarted(session, handler);
        handler.onEventCallBack(buildAguiEvent("TEXT_MESSAGE_CONTENT", session, 2, notice));
        emitRunFinished(session, 3, handler);
    }

    private void emitRunStarted(StreamSession session, AgentStreamHandler handler) {
        KnotSseEventObj started = buildAguiEvent("RUN_STARTED", session, 0, null);
        handler.onStart(started);
        handler.onEventCallBack(started);
        handler.onEventCallBack(buildAguiEvent("TEXT_MESSAGE_START", session, 1, null));
    }

    private void emitRunFinished(StreamSession session, int offset, AgentStreamHandler handler) {
        handler.onEventCallBack(buildAguiEvent("TEXT_MESSAGE_END", session, offset, null));
        handler.onComplete(buildAguiEvent("RUN_FINISHED", session, offset + 1, null));
    }

    private void awaitCompletion(String convId, CountDownLatch done, Disposable disposable, AgentStreamHandler handler) {
        int timeoutSec = config.getAgentTimeout() != null && config.getAgentTimeout() > 0 ? config.getAgentTimeout() : 120;
        try {
            if (!done.await(Duration.ofSeconds(timeoutSec).toMillis(), TimeUnit.MILLISECONDS)) {
                activeStreams.remove(convId);
                disposable.dispose();
                handler.onError(new IllegalStateException("LLM stream timed out after " + timeoutSec + "s"));
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            activeStreams.remove(convId);
            disposable.dispose();
            handler.onError(ex);
        }
    }

    private static KnotSseEventObj buildAguiEvent(
            String type, StreamSession session, int offset, String delta) {
        KnotSseEventObj ev = new KnotSseEventObj();
        ev.setType(type);
        ev.setTimestamp(System.currentTimeMillis());
        ev.setThreadId(session.threadId);
        ev.setRunId(session.runId);
        ev.setRole("assistant");
        if (type.startsWith("TEXT_MESSAGE_")) {
            ev.setMessageId(session.messageId);
        }
        ev.setOffset(offset);
        ev.setDelta(delta);
        return ev;
    }

    private static final class StreamSession {
        private final String threadId;
        private final String runId;
        private final String messageId;

        private StreamSession(String threadId, String runId, String messageId) {
            this.threadId = threadId;
            this.runId = runId;
            this.messageId = messageId;
        }

        private static StreamSession create(String threadId) {
            return new StreamSession(threadId, "run-" + UUID.randomUUID(), "msg-" + UUID.randomUUID());
        }
    }
}
