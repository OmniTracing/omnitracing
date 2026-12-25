package io.omnitracing.observation.ai.service.diagnosis.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.collect.Maps;
import io.omnitracing.common.util.JsonUtils;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.dto.chat.KnotSseEventObj;
import io.omnitracing.observation.ai.enums.StreamEventType;
import io.omnitracing.observation.ai.facade.enums.ConversationType;
import io.netty.resolver.DefaultAddressResolverGroup;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.netty.http.client.HttpClient;

import javax.annotation.Resource;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Knot Agent 客户端(WebClient + AG-UI SSE 流式),对齐 Knot Python SDK。
 *
 * @since M1.6 (Story 135358488 模块 F)
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "diagnosis.agent.provider", havingValue = "knot")
public class KnotAgentClient implements DiagnosisAgentClient {

    /** 对齐 Python SDK:User-Agent 标识。 */
    private static final String USER_AGENT = "knot-java-sdk/0.1.0";
    /** 对齐 Python SDK:鉴权 token 头。 */
    private static final String HEADER_API_TOKEN = "x-knot-api-token";
    /** 对齐 Python SDK:团队 token 时指定真实用户身份。 */
    private static final String HEADER_API_USER = "x-knot-api-user";

    /** chat 模式 SSE 路径前缀。 */
    private static final String CHAT_PATH_PREFIX = "/apigw/api/v1/agents/agui";
    /** chat_with_resume 模式 SSE 路径前缀。 */
    private static final String COMPLETIONS_PATH_PREFIX = "/apigw/api/v1/agents/chat/completions";
    /** cancel 路径后缀(挂载在 agui base 之下)。 */
    private static final String CANCEL_PATH = "/apigw/api/v1/agents/chat/cancel";
    /** 会话历史列表路径(§3.2 获取智能体会话列表)。 */
    private static final String SESSION_LIST_PATH = "/apigw/api/v1/agents/conversation_history/session/list";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final DiagnosisAppConfig config;
    private final WebClient webClient;

    /** chat 模式的活跃 SSE 订阅句柄,cancel 时 dispose。 */
    private final ConcurrentMap<String, Disposable> disposables = new ConcurrentHashMap<>();

    @Resource
    private DiagnosisConversationService diagnosisConversationService;

    public KnotAgentClient(DiagnosisAppConfig config) {
        this.config = config;
        HttpClient httpClient = HttpClient.create()
                .resolver(DefaultAddressResolverGroup.INSTANCE);
        this.webClient = WebClient.builder()
                .baseUrl(config.getAgentEndpoint())
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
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
        if (agentId == null || agentId.isEmpty()) {
            throw new IllegalArgumentException("knot: agent_id is required");
        }
        if (conversationId == null || conversationId.isEmpty()) {
            throw new IllegalArgumentException("knot: conversation_id is required");
        }
        return ConversationContext.builder()
                .conversationId(conversationId)
                .agentId(agentId)
                .model(config.getAgentDefaultModel())
                .newSession(false) // 复用已有会话,不标记 newSession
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

    // ===== Chat(chat 模式) =====

    @Override
    public void chat(ConversationContext ctx, String message, AgentStreamHandler handler) {
        requireTokenAndContext(ctx);
        ctx.setChatMode(ConversationContext.ChatMode.CHAT);
        runSseStream(
                ctx,
                CHAT_PATH_PREFIX + "/" + ctx.getAgentId(),
                buildBody(ctx, message, /*resumeMode*/ false, /*offset*/ 0),
                handler);
    }


    @Override
    public void cancel(ConversationContext ctx) {
        if (ctx == null) {
            return;
        }
        ConversationContext.ChatMode mode = ctx.getChatMode();
        if (mode == ConversationContext.ChatMode.RESUME) {
            cancelResume(ctx);
        } else {
            // CHAT 或 null(未启动对话)— 一律断 SSE,兜底
            cancelChat(ctx);
        }
    }

    private void cancelChat(ConversationContext ctx) {
        Disposable d = disposables.remove(ctx.getConversationId());
        if (d != null && !d.isDisposed()) {
            d.dispose();
            log.info("[knot-client] SSE disposed on cancel, conversationId={}", ctx.getConversationId());
        }
    }

    private void cancelResume(ConversationContext ctx) {
        String msgId = ctx.getMessageId();
        if (msgId == null || msgId.isEmpty()) {
            throw new IllegalStateException(
                    "knot: message_id is required for cancel (no cached message_id available)");
        }
        Map<String, Object> body = new HashMap<>();
        body.put("message_id", msgId);
        body.put("conversation_id", ctx.getConversationId());
        body.put("agent_id", ctx.getAgentId());

        try {
            ResponseEntity<String> resp = webClient.post()
                    .uri(CANCEL_PATH)
                    .headers(this::applyAuthHeaders)
                    .bodyValue(body)
                    .retrieve()
                    .toEntity(String.class)
                    .timeout(Duration.ofSeconds(config.getAgentTimeout()))
                    .block();
            if (resp == null || !resp.getStatusCode().is2xxSuccessful()) {
                int code = resp == null ? 0 : resp.getStatusCode().value();
                String errBody = resp == null ? "" : resp.getBody();
                throw new KnotApiException(code,
                        resp == null ? "knot cancel failed" : resp.getStatusCode().toString(),
                        truncate(errBody));
            }
            log.info("[knot-client] resume cancel POST ok, conversationId={}, messageId={}",
                    ctx.getConversationId(), msgId);
        } catch (KnotApiException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("knot: do cancel request: " + e, e);
        }
    }

    /**
     * 调用 Knot 历史接口(§3.2 会话列表)获取 session_id。
     *
     * <p>Knot SSE 响应不包含 session_id,需对话完成后通过历史接口查询。
     * 策略:获取最近 10 条 session,优先精确匹配 conversation_id,回退取最近一条。</p>
     *
     * @param agentId        Knot Agent ID
     * @param conversationId Knot conversation_id
     * @return session_id;获取失败或未找到时返回 null(不阻断流程)
     */
    private String fetchSessionId(String agentId, String conversationId) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("agent_id", agentId);
            body.put("page", 1);
            body.put("per_page", 10);

            ResponseEntity<String> resp = webClient.post()
                    .uri(SESSION_LIST_PATH)
                    .headers(this::applyAuthHeaders)
                    .bodyValue(body)
                    .retrieve()
                    .toEntity(String.class)
                    .timeout(Duration.ofSeconds(config.getAgentTimeout()))
                    .block();

            if (resp == null || !resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) {
                log.warn("[knot-client] fetchSessionId API failed, agentId={}, cid={}, status={}",
                        agentId, conversationId, resp == null ? 0 : resp.getStatusCode().value());
                return null;
            }

            JsonNode root = MAPPER.readTree(resp.getBody());
            // 响应格式可能是 { "list": [...] } 或直接是数组
            JsonNode sessions = root.has("list") ? root.get("list") : root;
            if (!sessions.isArray() || sessions.size() == 0) {
                log.warn("[knot-client] no sessions in response, agentId={}, cid={}",
                        agentId, conversationId);
                return null;
            }

            // 优先:精确匹配 conversation_id
            for (JsonNode session : sessions) {
                JsonNode cidNode = session.get("conversation_id");
                if (cidNode != null && conversationId.equals(cidNode.asText())) {
                    JsonNode sidNode = session.get("session_id");
                    if (sidNode != null) {
                        String sid = sidNode.asText();
                        log.info("[knot-client] session_id matched by conversation_id, sid={}, cid={}",
                                sid, conversationId);
                        return sid;
                    }
                }
            }

            // 回退:取最近一条 session 的 session_id
            JsonNode first = sessions.get(0);
            JsonNode sidNode = first.get("session_id");
            if (sidNode != null) {
                String sid = sidNode.asText();
                log.info("[knot-client] session_id fallback to most recent, sid={}, cid={}",
                        sid, conversationId);
                return sid;
            }

            log.warn("[knot-client] session_id field not found in session entries, agentId={}, cid={}",
                    agentId, conversationId);
            return null;
        } catch (Exception e) {
            log.warn("[knot-client] fetchSessionId error, agentId={}, cid={}, err={}",
                    agentId, conversationId, e.toString());
            return null;
        }
    }

    // ===== SSE 流核心执行 =====
    private void runSseStream(ConversationContext ctx, String endpoint,
                              Map<String, Object> initialBody,
                              AgentStreamHandler handler) {
        Flux<ServerSentEvent<String>> sse = webClient.post()
                .uri(endpoint)
                .headers(this::applyAuthHeaders)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(initialBody)
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), r -> r.bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .map(b -> (Throwable) new KnotApiException(
                                r.statusCode().value(), r.statusCode().toString(), truncate(b))))
                .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {
                })
                .timeout(Duration.ofSeconds(config.getAgentTimeout()));


        List<KnotSseEventObj> events = new ArrayList();
        sse.subscribe((event) -> {
            KnotSseEventObj knotSseEventObj = this.dispatchEvent(event, handler, ctx);
            if (knotSseEventObj != null) {
                events.add(knotSseEventObj);
            }

        }, (err) -> {
            log.error("chat error:", err);
            handler.onError(err);
        }, () -> {
            log.info("chat complete");

            //所有knot对话记录保存
            ConversationType type = config.getAgentTeamUser() != null && config.getAgentTeamUser().equals(ctx.getChatUser())
                    ? ConversationType.TEAM : ConversationType.PERSONAL;

            diagnosisConversationService.saveConversation(
                    JsonUtils.toString(events),
                    ctx.getMessageId(),
                    ctx.getConversationId(),
                    ctx.getChatUser(),
                    type);
        });

    }


    // ===== 请求头/请求体构造 =====

    private void applyAuthHeaders(org.springframework.http.HttpHeaders h) {
        h.set(HEADER_API_TOKEN, config.getAgentToken());
        h.set("User-Agent", USER_AGENT);
        h.set("Accept", "text/event-stream, application/json");
        String teamUser = nullSafe(config.getAgentTeamUser());
        if (!teamUser.isEmpty()) {
            h.set(HEADER_API_USER, teamUser);
        }
    }

    /**
     * 构造请求体(对齐 Python SDK 的 {@code {"input": {...}}} 结构)。
     */
    private Map<String, Object> buildBody(ConversationContext ctx, String message,
                                          boolean resumeMode, int offset) {
        Map<String, Object> input = new HashMap<>();
        input.put("message", message);
        input.put("stream", true);
        if (ctx.getConversationId() != null && !ctx.getConversationId().isEmpty()) {
            input.put("conversation_id", ctx.getConversationId());
        }
        if (ctx.isNewSession()) {
            input.put("new_session", true);
        }
        if (ctx.getModel() != null && !ctx.getModel().isEmpty()) {
            input.put("model", ctx.getModel());
        }
        if (Boolean.TRUE.equals(ctx.getEnableWebSearch())) {
            input.put("enable_web_search", true);
        }
        if (ctx.getTemperature() != null) {
            input.put("temperature", ctx.getTemperature());
        }
        if (ctx.getChatExtra() != null) {
            Map<String, Object> extra = ctx.getChatExtra().toPayload();
            if (!extra.isEmpty()) {
                input.put("chat_extra", extra);
            }
        }
        Map<String, Object> body = new HashMap<>();
        body.put("input", input);
        return body;
    }

    /**
     * 重试时的请求体:基于 initial body 注入 {@code from_cache} + {@code stream_cache_options.offset}。
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> buildResumeBody(ConversationContext ctx, Map<String, Object> initialBody, int offset) {
        Map<String, Object> body = new HashMap<>(initialBody);
        Map<String, Object> input = new HashMap<>((Map<String, Object>) body.get("input"));
        input.put("from_cache", true);
        Map<String, Object> opts = new HashMap<>();
        opts.put("offset", offset);
        input.put("stream_cache_options", opts);
        // 重试时不再发 new_session(SDK 语义)
        input.remove("new_session");
        body.put("input", input);
        return body;
    }

    // ===== SSE 事件分发 & message_id / offset 解析 =====

    private KnotSseEventObj dispatchEvent(ServerSentEvent<String> event, AgentStreamHandler handler,
                                          ConversationContext ctx) {
        String data = event.data() == null ? "" : event.data();

        // DONE 事件
        if ("[DONE]".equals(data)) {
            return null;
        }

        KnotSseEventObj knotSseEventObj = JsonUtils.toObject(data, KnotSseEventObj.class);

        // 从 rawEvent 回填 Knot 平台返回的 conversation_id / session_id / message_id(仅首次解析到时设置)
        Map<String, Object> raw = knotSseEventObj.getRawEvent();
        if (raw != null) {
            // message_id 每轮对话一个,持续更新为最新值
            Object mid = raw.get("message_id");
            if (mid != null) {
                ctx.setMessageId(mid.toString());
            }
        }

        String eventType = knotSseEventObj.getType();
        switch (eventType) {
            case "RUN_STARTED":
                handler.onStart(knotSseEventObj);
                break;
            case "RUN_FINISHED":
                handler.onComplete(knotSseEventObj);
                break;
            case "RUN_ERROR":
                handler.onError(new RuntimeException(knotSseEventObj.getDelta()));
                break;
            default:
                handler.onEventCallBack(knotSseEventObj);
                break;
        }
        return knotSseEventObj;
    }

    /**
     * 从 TEXT_MESSAGE_CONTENT / THINKING_DELTA 事件提取真正的文本片段。
     *
     * <p>AG-UI 约定增量文本在顶层 {@code delta} 字段;Knot 同时在 {@code rawEvent.content}
     * 冗余一份。优先 delta,回退 rawEvent.content;两者均缺失时返回空串,避免把整个 JSON
     * 当文本拼进 {@code analysis_summary}。</p>
     *
     * @param node 已解析的 data JSON 节点(可能为 null)
     * @param data 原始 data 字符串(非 JSON 时回退返回)
     * @return 文本片段
     */
    private String extractDelta(JsonNode node, String data) {
        if (node != null && node.isObject()) {
            JsonNode delta = node.get("delta");
            if (delta != null && delta.isTextual()) {
                return delta.asText();
            }
            JsonNode raw = node.get("rawEvent");
            if (raw != null && raw.isObject()) {
                JsonNode content = raw.get("content");
                if (content != null && content.isTextual()) {
                    return content.asText();
                }
            }
            return "";
        }
        return data;
    }

    private String extractMessageId(String data) {
        if (data == null || data.isEmpty()) {
            return null;
        }
        JsonNode node = tryReadTree(data);
        if (node != null && node.isObject()) {
            JsonNode mid = node.get("messageId");
            if (mid != null && mid.isTextual() && !mid.asText().isEmpty()) {
                return mid.asText();
            }
            JsonNode raw = node.get("rawEvent");
            if (raw != null && raw.isObject()) {
                JsonNode mid2 = raw.get("message_id");
                if (mid2 != null && mid2.isTextual() && !mid2.asText().isEmpty()) {
                    return mid2.asText();
                }
            }
        }
        return data;
    }

    private JsonNode tryReadTree(String data) {
        if (data == null || data.isEmpty()) {
            return null;
        }
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().readTree(data);
        } catch (Exception ignore) {
            return null;
        }
    }

    /**
     * 将 JsonNode 转为 Map&lt;String, Object&gt;,用于构造 StreamEventContext 的 rawEvent。
     * 非对象节点(数组/值/null)返回 null。
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> jsonNodeToMap(JsonNode node) {
        if (node == null || !node.isObject()) {
            return null;
        }
        try {
            return new ObjectMapper().convertValue(node, Map.class);
        } catch (Exception e) {
            return null;
        }
    }

    // ===== 工具方法 =====

    private void requireTokenAndContext(ConversationContext ctx) {
        String token = config.getAgentToken();
        if (token == null || token.isEmpty()) {
            throw new IllegalStateException("diagnosis.agent.token not configured");
        }
        if (ctx == null || ctx.getConversationId() == null || ctx.getConversationId().isEmpty()) {
            throw new IllegalArgumentException("knot: conversation_id is required");
        }
        if (ctx.getAgentId() == null || ctx.getAgentId().isEmpty()) {
            throw new IllegalArgumentException("knot: agent_id is required");
        }
    }

    private String nullSafe(String s) {
        return s == null ? "" : s;
    }

    private String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() > (8 << 10) ? s.substring(0, 8 << 10) : s;
    }

    private void sleepQuiet(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
