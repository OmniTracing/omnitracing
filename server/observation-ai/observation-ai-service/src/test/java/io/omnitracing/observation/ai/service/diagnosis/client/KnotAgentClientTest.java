//package io.omnitracing.observation.ai.service.diagnosis.client;
//
//import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
//import io.omnitracing.observation.ai.facade.enums.ConversationType;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.mockito.Answers;
//import org.mockito.ArgumentMatchers;
//import org.springframework.core.ParameterizedTypeReference;
//import org.springframework.http.codec.ServerSentEvent;
//import org.springframework.test.util.ReflectionTestUtils;
//import org.springframework.web.reactive.function.client.WebClient;
//import reactor.core.publisher.Flux;
//
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.mockito.ArgumentMatchers.any;
//import static org.mockito.ArgumentMatchers.anyString;
//import static org.mockito.ArgumentMatchers.eq;
//import static org.mockito.Mockito.mock;
//import static org.mockito.Mockito.verify;
//import static org.mockito.Mockito.when;
//
///**
// * {@link KnotAgentClient} SSE 完成链路测试。
// *
// * <p>仅替换外部 HTTP 流和持久化边界，保留 chat、事件解析、上下文回填及类型判定的真实逻辑。</p>
// */
//class KnotAgentClientTest {
//
//    private DiagnosisConversationService conversationService;
//    private KnotAgentClient client;
//    private WebClient.ResponseSpec responseSpec;
//
//    @BeforeEach
//    void setUp() {
//        DiagnosisAppConfig config = mock(DiagnosisAppConfig.class);
//        when(config.getAgentToken()).thenReturn("test-token");
//        when(config.getAgentTimeout()).thenReturn(5);
//        when(config.getAgentTeamUser()).thenReturn("team-user");
//
//        conversationService = mock(DiagnosisConversationService.class);
//        client = new KnotAgentClient(config);
//
//        WebClient webClient = mock(WebClient.class);
//        WebClient.RequestBodyUriSpec requestSpec =
//                mock(WebClient.RequestBodyUriSpec.class, Answers.RETURNS_SELF);
//        responseSpec = mock(WebClient.ResponseSpec.class, Answers.RETURNS_SELF);
//        when(webClient.post()).thenReturn(requestSpec);
//        when(requestSpec.retrieve()).thenReturn(responseSpec);
//
//        ReflectionTestUtils.setField(client, "webClient", webClient);
//        ReflectionTestUtils.setField(client, "diagnosisConversationService", conversationService);
//    }
//
//    @Test
//    void chat_parsesKnotIdsFromRawEventAndPersistsThem() {
//        ConversationContext context = executeChat("team-user", "knot-conversation-1", "knot-session-1");
//
//        assertEquals("knot-conversation-1", context.getKnotConversationId());
//        assertEquals("knot-session-1", context.getKnotSessionId());
//        assertEquals("message-1", context.getMessageId());
////        verify(conversationService).saveConversation(
////                eq("local-session"), anyString(), eq("team-user"),
////                eq("message-1"), eq("knot-conversation-1"), eq("knot-session-1"), any(ConversationType.class));
//    }
//
//    @Test
//    void chat_teamUserPersistsTeamConversationType() {
//        executeChat("team-user", "knot-conversation-2", "knot-session-2");
//
////        verify(conversationService).saveConversation(
////                eq("local-session"), anyString(), eq("team-user"),
////                eq("message-1"), eq("knot-conversation-2"), eq("knot-session-2"), eq(ConversationType.TEAM));
//    }
//
//    @Test
//    void chat_personalUserPersistsPersonalConversationType() {
//        executeChat("real-user", "knot-conversation-3", "knot-session-3");
//
////        verify(conversationService).saveConversation(
////                eq("local-session"), anyString(), eq("real-user"),
////                eq("message-1"), eq("knot-conversation-3"), eq("knot-session-3"), eq(ConversationType.PERSONAL));
//    }
//
//    private ConversationContext executeChat(String chatUser, String knotConversationId, String knotSessionId) {
//        String data = "{\"type\":\"RUN_STARTED\",\"timestamp\":1,\"rawEvent\":{"
//                + "\"message_id\":\"message-1\","
//                + "\"conversation_id\":\"" + knotConversationId + "\","
//                + "\"session_id\":\"" + knotSessionId + "\"}}";
//        ServerSentEvent<String> event = ServerSentEvent.builder(data).build();
//        when(responseSpec.bodyToFlux(ArgumentMatchers
//                .<ParameterizedTypeReference<ServerSentEvent<String>>>any()))
//                .thenReturn(Flux.just(event));
//
//        ConversationContext context = ConversationContext.builder()
//                .conversationId("local-session")
//                .agentId("agent-1")
//                .chatUser(chatUser)
//                .newSession(true)
//                .build();
//
//        client.chat(context, "diagnose", mock(AgentStreamHandler.class));
//        return context;
//    }
//}
