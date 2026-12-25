package io.omnitracing.alerthub.client.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import io.omnitracing.alerthub.client.ai.dto.AnalysisSummaryRespDTO;
import io.omnitracing.alerthub.client.ai.dto.IncidentAnalysisDTO;
import io.omnitracing.alerthub.util.JsonUtils;
import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;

/**
 * Envelope handling against the exact JSON observation-ai's {@code BaseResponse} produces
 * ({@code code} is a <em>string</em> "200", unlike data-api-server's integer 0).
 */
public class ObservationAiClientTest {

    private static final TypeReference<ObservationAiClient.Envelope<AnalysisSummaryRespDTO>> SUMMARY =
            new TypeReference<ObservationAiClient.Envelope<AnalysisSummaryRespDTO>>() { };
    private static final TypeReference<ObservationAiClient.Envelope<ObservationAiClient.BatchResult>> BATCH =
            new TypeReference<ObservationAiClient.Envelope<ObservationAiClient.BatchResult>>() { };

    @Test
    public void unwrapsSuccessEnvelope() throws IOException {
        String json = "{\"code\":\"200\",\"message\":\"success\","
                + "\"data\":{\"summary\":\"full\",\"simplificationSummary\":\"short\"}}";
        AnalysisSummaryRespDTO d = ObservationAiClient.unwrap("/x", json, SUMMARY);
        Assert.assertEquals("full", d.getSummary());
        Assert.assertEquals("short", d.getSimplificationSummary());
    }

    @Test
    public void toleratesUnknownFields() throws IOException {
        // observation-ai adding a field must not break alerthub.
        String json = "{\"code\":\"200\",\"data\":{\"summary\":\"s\",\"newField\":1},\"traceId\":\"t\"}";
        Assert.assertEquals("s", ObservationAiClient.unwrap("/x", json, SUMMARY).getSummary());
    }

    @Test
    public void businessFailureBecomesIOException() {
        // Same outcome as Dubbo BaseRpcResponse#success()==false: call sites degrade/wrap.
        String json = "{\"code\":\"400\",\"message\":\"incidentId不能为空\"}";
        try {
            ObservationAiClient.unwrap("/x", json, SUMMARY);
            Assert.fail("expected IOException");
        } catch (IOException e) {
            Assert.assertTrue(e.getMessage().contains("code=400"));
            Assert.assertTrue(e.getMessage().contains("incidentId不能为空"));
        }
    }

    @Test(expected = IOException.class)
    public void integerZeroCodeIsNotSuccess() throws IOException {
        // Guards against copying the data-api-server convention ({"code":0}) by mistake.
        ObservationAiClient.unwrap("/x", "{\"code\":0,\"data\":{}}", SUMMARY);
    }

    @Test(expected = IOException.class)
    public void emptyBodyIsFailure() throws IOException {
        ObservationAiClient.unwrap("/x", "", SUMMARY);
    }

    @Test(expected = IOException.class)
    public void malformedBodyIsFailure() throws IOException {
        ObservationAiClient.unwrap("/x", "<html>502 Bad Gateway</html>", SUMMARY);
    }

    @Test
    public void unwrapsBatchMap() throws IOException {
        String json = "{\"code\":\"200\",\"data\":{\"result\":{\"a\":true,\"b\":false}}}";
        Map<String, Boolean> m = ObservationAiClient.unwrap("/x", json, BATCH).getResult();
        Assert.assertEquals(Boolean.TRUE, m.get("a"));
        Assert.assertEquals(Boolean.FALSE, m.get("b"));
    }

    @Test
    public void kafkaMessageKeepsWireFieldNames() {
        // IncidentAnalysisDTO is consumed by observation-ai by JSON name; a rename here
        // would silently drop fields on the consumer side.
        IncidentAnalysisDTO dto = IncidentAnalysisDTO.builder()
                .incidentId("i").title("t").description("d").severity("2")
                .groupId(1L).groupName("g").eventTime(9L)
                .labels(Collections.singletonMap("k", "v")).build();
        Map<String, Object> m = JsonUtils.toObject(JsonUtils.toString(dto),
                new TypeReference<Map<String, Object>>() { });
        for (String k : new String[]{"incidentId", "title", "description", "severity",
                "groupId", "groupName", "eventTime", "labels"}) {
            Assert.assertTrue("missing wire field " + k, m.containsKey(k));
        }
        Assert.assertEquals(8, m.size());
    }
}
