package io.omnitracing.alerthub.service;

import com.sun.net.httpserver.HttpServer;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.repository.domain.AlertEventPO;
import io.omnitracing.alerthub.repository.domain.HisIncidentPO;
import io.omnitracing.alerthub.repository.domain.HisIncidentRespondersPO;
import io.omnitracing.alerthub.repository.mapper.AlertEventMapper;
import io.omnitracing.alerthub.repository.mapper.HisIncidentMapper;
import io.omnitracing.alerthub.repository.mapper.HisIncidentRespondersMapper;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestHighLevelClient;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

public class AlertHubAsyncEsSyncServiceTest {

    private HttpServer esServer;
    private RestHighLevelClient esClient;
    private ApolloApplicationConfig config;
    private HisIncidentMapper incidentMapper;
    private HisIncidentRespondersMapper respondersMapper;
    private AlertEventMapper alertEventMapper;
    private AlertHubAsyncEsSyncService service;

    private List<String> recordedRequests;
    private List<String> recordedBodies;
    private AtomicBoolean indexExists;
    private AtomicInteger indexStatusCode;

    @Before
    public void setUp() throws IOException {
        recordedRequests = Collections.synchronizedList(new ArrayList<>());
        recordedBodies = Collections.synchronizedList(new ArrayList<>());
        indexExists = new AtomicBoolean(false);
        indexStatusCode = new AtomicInteger(201);

        esServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        esServer.createContext("/", exchange -> {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            recordedRequests.add(method + " " + path);
            recordedBodies.add(body);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.getResponseHeaders().set("X-Elastic-Product", "Elasticsearch");
            if ("HEAD".equals(method)) {
                exchange.sendResponseHeaders(indexExists.get() ? 200 : 404, -1);
                exchange.close();
                return;
            }
            String resp;
            int status;
            if ("GET".equals(method) && "/".equals(path)) {
                status = 200;
                resp = "{\"name\":\"node-1\",\"cluster_name\":\"test\",\"cluster_uuid\":\"uuid-1\","
                        + "\"version\":{\"number\":\"7.17.24\",\"build_flavor\":\"default\",\"build_type\":\"docker\","
                        + "\"build_hash\":\"abc\",\"build_date\":\"2024-01-01T00:00:00.000Z\",\"build_snapshot\":false,"
                        + "\"lucene_version\":\"8.11.3\",\"minimum_wire_compatibility_version\":\"6.8.0\","
                        + "\"minimum_index_compatibility_version\":\"6.0.0-beta1\"},"
                        + "\"tagline\":\"You Know, for Search\"}";
            } else if (path.contains("/_doc/")) {
                status = indexStatusCode.get();
                resp = status < 300
                        ? "{\"_index\":\"alerthub-event\",\"_type\":\"_doc\",\"_id\":\"42\",\"_version\":1,\"result\":\"created\",\"_shards\":{\"total\":1,\"successful\":1,\"failed\":0},\"_seq_no\":0,\"_primary_term\":1}"
                        : "{\"error\":{\"type\":\"unavailable\",\"reason\":\"es down\"},\"status\":503}";
            } else {
                status = 200;
                resp = "{\"acknowledged\":true,\"shards_acknowledged\":true,\"index\":\"alerthub-event\"}";
            }
            byte[] bytes = resp.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        esServer.start();
        int port = esServer.getAddress().getPort();
        esClient = new RestHighLevelClient(RestClient.builder(new HttpHost("127.0.0.1", port, "http")));

        config = new ApolloApplicationConfig();
        ReflectionTestUtils.setField(config, "esSyncMode", "async");
        ReflectionTestUtils.setField(config, "alertHubIncidentIndexName", "alerthub-incident");
        ReflectionTestUtils.setField(config, "alertHubEventIndexName", "alerthub-event");

        incidentMapper = mock(HisIncidentMapper.class);
        respondersMapper = mock(HisIncidentRespondersMapper.class);
        alertEventMapper = mock(AlertEventMapper.class);
        Executor directExecutor = Runnable::run;

        service = new AlertHubAsyncEsSyncService();
        ReflectionTestUtils.setField(service, "restHighLevelClient", esClient);
        ReflectionTestUtils.setField(service, "config", config);
        ReflectionTestUtils.setField(service, "incidentMapper", incidentMapper);
        ReflectionTestUtils.setField(service, "incidentRespondersMapper", respondersMapper);
        ReflectionTestUtils.setField(service, "alertEventMapper", alertEventMapper);
        ReflectionTestUtils.setField(service, "asyncTaskExecutor", directExecutor);
    }

    @After
    public void tearDown() throws IOException {
        if (esClient != null) {
            esClient.close();
        }
        if (esServer != null) {
            esServer.stop(0);
        }
    }

    @Test
    public void cdcModeIsNoOp() {
        ReflectionTestUtils.setField(config, "esSyncMode", "cdc");
        assertFalse(service.isAsyncEnabled());

        service.syncAlertEventAsync(sampleEvent());
        service.syncIncidentByIncidentIdAsync("inc-1");
        service.syncAlertEventByIdAsync(1L);

        assertTrue(recordedRequests.isEmpty());
        verifyNoInteractions(incidentMapper, respondersMapper, alertEventMapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void buildsDocumentsMatchingFlinkCdcSchema() {
        Map<String, Object> eventDoc = AlertHubAsyncEsSyncService.buildEventDocument(sampleEvent());
        assertEquals(42L, eventDoc.get("id"));
        assertEquals(1700000000L, eventDoc.get("startTime"));
        List<Map<String, String>> eventLabels = (List<Map<String, String>>) eventDoc.get("labels");
        assertEquals(1, eventLabels.size());
        assertEquals("service", eventLabels.get(0).get("key"));
        assertEquals("payment", eventLabels.get(0).get("val"));
        assertEquals("string", eventLabels.get(0).get("labelType"));

        HisIncidentRespondersPO responder = new HisIncidentRespondersPO();
        responder.setIncidentId("inc-42");
        responder.setResponderId("alice");
        responder.setAssignedAt(1700000010L);
        responder.setAckAt(1700000020L);
        Map<String, Object> incDoc = AlertHubAsyncEsSyncService.buildIncidentDocument(
                sampleIncident(), Collections.singletonList(responder));
        assertEquals("inc-42", incDoc.get("incidentId"));
        assertEquals("group-hash", incDoc.get("aggMode"));
        List<Map<String, Object>> responders = (List<Map<String, Object>>) incDoc.get("responders");
        assertEquals("alice", responders.get(0).get("personId"));
        assertEquals(1700000010L, responders.get(0).get("assignedAt"));
        assertEquals(1700000020L, responders.get(0).get("ackAt"));
    }

    @Test
    public void createsMissingIndexWithNestedMappingsAndIndexesEvent() {
        indexExists.set(false);
        assertTrue(service.isAsyncEnabled());

        service.syncAlertEventAsync(sampleEvent());

        assertTrue(recordedRequests.contains("HEAD /alerthub-event"));
        assertTrue(recordedRequests.contains("PUT /alerthub-event"));
        assertTrue(recordedRequests.contains("PUT /alerthub-event/_doc/42"));
        int createIdx = recordedRequests.indexOf("PUT /alerthub-event");
        assertTrue(recordedBodies.get(createIdx).contains("\"nested\""));
        int docIdx = recordedRequests.indexOf("PUT /alerthub-event/_doc/42");
        assertTrue(recordedBodies.get(docIdx).contains("\"labelType\":\"string\""));
    }

    @Test
    public void swallowsEsExceptionsWithoutPropagating() {
        indexExists.set(true);
        indexStatusCode.set(503);

        service.syncAlertEventAsync(sampleEvent());

        assertFalse(recordedRequests.contains("PUT /alerthub-event"));
        assertTrue(recordedRequests.contains("PUT /alerthub-event/_doc/42"));
    }

    private static AlertEventPO sampleEvent() {
        AlertEventPO po = new AlertEventPO();
        po.setId(42L);
        po.setGroupId(7L);
        po.setDatasourceId(3L);
        po.setDatasourceType("prometheus");
        po.setTitle("High error rate");
        po.setDescription("5xx spike");
        po.setAlertId("alert-42");
        po.setHash("hash-42");
        po.setStatus(1);
        po.setSeverity(1);
        po.setEventTime(1700000000L);
        po.setLabels("{\"service\":\"payment\"}");
        po.setCreateAt(new Date(1700000000_000L));
        po.setUpdateAt(new Date(1700000000_000L));
        po.setCreateBy("system");
        po.setUpdateBy("system");
        return po;
    }

    private static HisIncidentPO sampleIncident() {
        HisIncidentPO po = new HisIncidentPO();
        po.setId(99L);
        po.setIncidentId("inc-42");
        po.setGroupId(7L);
        po.setGroupName("payments");
        po.setDatasourceId(3L);
        po.setTitle("Payment outage");
        po.setHash("hash-inc");
        po.setSeverity(1);
        po.setStatus(1);
        po.setAlertCnt(3L);
        po.setAggrMode("group-hash");
        po.setProgress("triggered");
        po.setStartTime(1700000000L);
        po.setLastTime(1700000030L);
        po.setLabels("{\"env\":\"demo\"}");
        return po;
    }
}
