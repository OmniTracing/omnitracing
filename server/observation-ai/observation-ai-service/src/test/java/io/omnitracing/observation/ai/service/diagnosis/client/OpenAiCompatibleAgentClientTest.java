package io.omnitracing.observation.ai.service.diagnosis.client;

import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.dto.chat.KnotSseEventObj;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenAiCompatibleAgentClientTest {

    @Test
    void extractsDeltaContentFromSseChunk() {
        String chunk = "{\"choices\":[{\"delta\":{\"content\":\"root cause\"}}]}";
        assertEquals("root cause", OpenAiCompatibleAgentClient.extractDeltaContent(chunk));
        assertNull(OpenAiCompatibleAgentClient.extractDeltaContent("[DONE]"));
        assertNull(OpenAiCompatibleAgentClient.extractDeltaContent("not-json"));
    }

    @Test
    void buildsOpenAiChatCompletionsRequestBody() {
        DiagnosisAppConfig cfg = new DiagnosisAppConfig();
        ReflectionTestUtils.setField(cfg, "agentDefaultModel", "gpt-4o-mini");
        OpenAiCompatibleAgentClient client = new OpenAiCompatibleAgentClient(cfg);
        ConversationContext ctx = client.newConversation("default");
        ctx.setTemperature(0.2);

        Map<String, Object> body = client.buildRequestBody(ctx, "diagnose latency spike");
        assertEquals("gpt-4o-mini", body.get("model"));
        assertEquals(Boolean.TRUE, body.get("stream"));
        assertEquals(0.2, body.get("temperature"));
    }

    @Test
    void emitsGracefulNoticeWhenEndpointOrTokenMissing() {
        DiagnosisAppConfig cfg = new DiagnosisAppConfig();
        OpenAiCompatibleAgentClient client = new OpenAiCompatibleAgentClient(cfg);
        ConversationContext ctx = client.newConversation("default");
        List<String> lifecycleEvents = new ArrayList<>();
        List<String> callbackTypes = new ArrayList<>();
        List<String> deltas = new ArrayList<>();

        client.chat(ctx, "hello", new AgentStreamHandler() {
            @Override
            public void onStart(KnotSseEventObj ev) {
                lifecycleEvents.add(ev.getType());
            }

            @Override
            public void onEventCallBack(KnotSseEventObj ev) {
                callbackTypes.add(ev.getType());
                if (ev.getDelta() != null) {
                    deltas.add(ev.getDelta());
                }
            }

            @Override
            public void onComplete(KnotSseEventObj ev) {
                lifecycleEvents.add(ev.getType());
            }
        });

        assertEquals(List.of("RUN_STARTED", "RUN_FINISHED"), lifecycleEvents);
        assertEquals(
                List.of("RUN_STARTED", "TEXT_MESSAGE_START", "TEXT_MESSAGE_CONTENT", "TEXT_MESSAGE_END"),
                callbackTypes);
        assertEquals(1, deltas.size());
        assertTrue(deltas.get(0).contains("without an LLM endpoint/API key configured"));
    }
}
