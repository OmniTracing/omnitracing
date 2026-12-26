package io.omnitracing.observation.ai.service.diagnosis.client;

import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.dto.chat.KnotSseEventObj;
import io.omnitracing.observation.ai.facade.enums.ConversationType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class DavisAgentClientTest {

    private DiagnosisAppConfig config;
    private DiagnosisConversationService conversationService;

    @BeforeEach
    void setUp() {
        config = new DiagnosisAppConfig();
        ReflectionTestUtils.setField(config, "agentEndpoint", "http://davis-agent:8090");
        ReflectionTestUtils.setField(config, "agentDefaultModel", "deepseek-chat");
        ReflectionTestUtils.setField(config, "agentTimeout", 15);
        ReflectionTestUtils.setField(config, "agentTeamUser", "system-bot");
        conversationService = mock(DiagnosisConversationService.class);
    }

    @Test
    void streamsAguiToolAndTextEventsAndPersistsConversation() {
        String ssePayload = String.join("\n",
                "event: RUN_STARTED",
                "data: {\"type\":\"RUN_STARTED\",\"threadId\":\"conv-1\",\"runId\":\"run-1\"}",
                "",
                "event: TOOL_CALL_START",
                "data: {\"type\":\"TOOL_CALL_START\",\"toolCallId\":\"call-1\",\"toolCallName\":\"investigate_incident\"}",
                "",
                "event: TOOL_CALL_RESULT",
                "data: {\"type\":\"TOOL_CALL_RESULT\",\"toolCallId\":\"call-1\",\"toolCallName\":\"investigate_incident\",\"content\":\"### ok\",\"durationMs\":42}",
                "",
                "event: TEXT_MESSAGE_CONTENT",
                "data: {\"type\":\"TEXT_MESSAGE_CONTENT\",\"messageId\":\"msg-99\",\"delta\":\"根因已定位\"}",
                "",
                "event: RUN_FINISHED",
                "data: {\"type\":\"RUN_FINISHED\",\"messageId\":\"msg-99\",\"rawEvent\":{\"message_id\":\"msg-99\"}}",
                "",
                "data: [DONE]",
                "");

        ExchangeFunction fx = req -> Mono.just(ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_EVENT_STREAM_VALUE)
                .body(ssePayload)
                .build());

        DavisAgentClient client = new DavisAgentClient(
                config,
                WebClient.builder().exchangeFunction(fx),
                conversationService);

        ChatExtra extra = ChatExtra.builder()
                .backgroundKnowledge("prior summary")
                .pageContext(Collections.singletonMap("serviceName", "checkout"))
                .build();
        ConversationContext ctx = ConversationContext.builder()
                .conversationId("conv-1")
                .chatUser("alice")
                .model("deepseek-chat")
                .chatExtra(extra)
                .newSession(true)
                .build();

        Map<String, Object> reqBody = client.buildRequestPayload(ctx, "为什么超时？");
        assertEquals("conv-1", reqBody.get("conversationId"));
        assertEquals("prior summary", reqBody.get("backgroundKnowledge"));

        List<String> receivedTypes = new ArrayList<>();
        List<String> receivedToolNames = new ArrayList<>();
        StringBuilder text = new StringBuilder();

        client.chat(ctx, "为什么超时？", new AgentStreamHandler() {
            @Override
            public void onStart(KnotSseEventObj ev) {
                receivedTypes.add("START:" + ev.getType());
            }

            @Override
            public void onEventCallBack(KnotSseEventObj ev) {
                receivedTypes.add(ev.getType());
                if (ev.getToolCallName() != null) {
                    receivedToolNames.add(ev.getToolCallName());
                }
                if (ev.getDelta() != null) {
                    text.append(ev.getDelta());
                }
            }

            @Override
            public void onComplete(KnotSseEventObj ev) {
                receivedTypes.add("END:" + ev.getType());
            }
        });

        assertEquals("根因已定位", text.toString());
        assertEquals(List.of("investigate_incident", "investigate_incident"), receivedToolNames);
        assertFalse(ctx.isNewSession());
        assertEquals("msg-99", ctx.getMessageId());
        verify(conversationService).saveConversation(
                anyString(),
                eq("msg-99"),
                eq("conv-1"),
                eq("alice"),
                eq(ConversationType.PERSONAL));
    }
}
