package io.omnitracing.flink.jaeger.trace.processor.core;

import com.google.protobuf.ByteString;
import io.jaegertracing.api_v2.Model;
import io.omnitracing.flink.jaeger.trace.processor.cache.TopologyCacheManager;
import io.omnitracing.flink.jaeger.trace.processor.client.NebulaGraphClient;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApiEndpointModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApplicationDataModel;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

public class JaegerTopologyCoreTest {

    @Before
    public void clearCaches() {
        TopologyCacheManager.APP_VERTEX_CACHE.invalidateAll();
        TopologyCacheManager.APP_EDGE_CACHE.invalidateAll();
        TopologyCacheManager.API_ENDPOINT_VERTEX_CACHE.invalidateAll();
        TopologyCacheManager.API_ENDPOINT_EDGE_CACHE.invalidateAll();
    }

    @Test
    public void parsesSpansExtractsTopologyDeduplicatesAndWritesNgql() {
        ByteString traceId = ByteString.copyFrom(new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16});
        ByteString rootId = ByteString.copyFrom(new byte[]{0, 0, 0, 0, 0, 0, 0, 1});
        ByteString clientId = ByteString.copyFrom(new byte[]{0, 0, 0, 0, 0, 0, 0, 2});
        ByteString serverId = ByteString.copyFrom(new byte[]{0, 0, 0, 0, 0, 0, 0, 3});
        ByteString dbId = ByteString.copyFrom(new byte[]{0, 0, 0, 0, 0, 0, 0, 4});

        JaegerSpanParser parser = new JaegerSpanParser();
        assertNull(parser.parse(new byte[]{0x01, 0x02}));

        Span root = parser.parse(buildHttpSpan(traceId, rootId, null, "api-gateway", "server", "/api/orders", "POST"));
        Span client = parser.parse(buildHttpSpan(traceId, clientId, rootId, "api-gateway", "client", "/orders", "POST"));
        Span server = parser.parse(buildHttpSpan(traceId, serverId, clientId, "order-service", "server", "/orders", "POST"));
        Span db = parser.parse(buildMysqlSpan(traceId, dbId, serverId, "order-service"));

        assertNotNull(root);
        assertNotNull(client);
        assertNotNull(server);
        assertNotNull(db);
        assertEquals("default", server.getNamespace());

        TopologyWindowProcessor processor = new TopologyWindowProcessor();
        Map<String, List<Span>> grouped = TopologyWindowProcessor.groupByTraceId(Arrays.asList(root, client, server, db));

        List<WindowApplicationDataModel> appWindows = processor.processApplicationTopology(grouped);
        List<WindowApiEndpointModel> apiWindows = processor.processApiEndpointTopology(grouped);
        assertEquals(1, appWindows.size());
        assertEquals(1, apiWindows.size());
        assertEquals(3, appWindows.get(0).getVertexDataModelSet().size());
        assertEquals(2, appWindows.get(0).getEdgeDataModelSet().size());
        assertEquals(2, apiWindows.get(0).getApiEndpointSets().size());
        assertEquals(1, apiWindows.get(0).getEdgeDataSets().size());

        // Second pass hits Guava dedup caches and yields no redundant writes
        assertTrue(processor.processApplicationTopology(grouped).isEmpty());
        assertTrue(processor.processApiEndpointTopology(grouped).isEmpty());

        NebulaGraphClient mockClient = mock(NebulaGraphClient.class);
        try (NebulaTopologyWriter writer = new NebulaTopologyWriter(mockClient)) {
            writer.writeApplicationWindow(appWindows.get(0));
            writer.writeApiEndpointWindow(apiWindows.get(0));
        }

        ArgumentCaptor<String> ngqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(mockClient, atLeastOnce()).executeNGql(ngqlCaptor.capture());
        List<String> executed = ngqlCaptor.getAllValues();
        assertTrue(executed.stream().anyMatch(sql -> sql.startsWith("insert vertex service_node")));
        assertTrue(executed.stream().anyMatch(sql -> sql.startsWith("INSERT VERTEX api_endpoint")));
        assertTrue(executed.stream().anyMatch(sql -> sql.startsWith("insert edge call(lastRequestTime)")));
    }

    private static byte[] buildHttpSpan(
            ByteString traceId,
            ByteString spanId,
            ByteString parentId,
            String serviceName,
            String kind,
            String route,
            String method
    ) {
        Model.Span.Builder b = Model.Span.newBuilder()
                .setTraceId(traceId)
                .setSpanId(spanId)
                .setOperationName(method + " " + route)
                .setProcess(Model.Process.newBuilder()
                        .setServiceName(serviceName)
                        .addTags(strTag("service.namespace", "default"))
                        .build())
                .addTags(strTag("span.kind", kind))
                .addTags(strTag("http.scheme", "http"))
                .addTags(strTag("http.route", route))
                .addTags(strTag("http.method", method));
        if (parentId != null) {
            b.addReferences(Model.SpanRef.newBuilder()
                    .setTraceId(traceId)
                    .setSpanId(parentId)
                    .setRefType(Model.SpanRefType.CHILD_OF)
                    .build());
        }
        return b.build().toByteArray();
    }

    private static byte[] buildMysqlSpan(
            ByteString traceId,
            ByteString spanId,
            ByteString parentId,
            String serviceName
    ) {
        return Model.Span.newBuilder()
                .setTraceId(traceId)
                .setSpanId(spanId)
                .setOperationName("SELECT orders")
                .setProcess(Model.Process.newBuilder()
                        .setServiceName(serviceName)
                        .addTags(strTag("service.namespace", "default"))
                        .build())
                .addTags(strTag("span.kind", "client"))
                .addTags(strTag("db.system", "mysql"))
                .addTags(strTag("db.name", "omnitracing"))
                .addTags(strTag("net.peer.name", "mysql"))
                .addTags(Model.KeyValue.newBuilder().setKey("net.peer.port").setVInt64(3306L).build())
                .addReferences(Model.SpanRef.newBuilder()
                        .setTraceId(traceId)
                        .setSpanId(parentId)
                        .setRefType(Model.SpanRefType.CHILD_OF)
                        .build())
                .build()
                .toByteArray();
    }

    private static Model.KeyValue strTag(String key, String value) {
        return Model.KeyValue.newBuilder().setKey(key).setVStr(value).build();
    }
}
