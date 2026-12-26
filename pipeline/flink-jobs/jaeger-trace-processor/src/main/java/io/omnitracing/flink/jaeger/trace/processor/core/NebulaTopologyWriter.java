package io.omnitracing.flink.jaeger.trace.processor.core;

import com.google.common.collect.Lists;
import io.omnitracing.flink.jaeger.trace.processor.client.NebulaGraphClient;
import io.omnitracing.flink.jaeger.trace.processor.config.NebulaGraphConfig;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.ApiEndpointModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.EdgeDataModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.VertexDataModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApiEndpointModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApplicationDataModel;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;

/**
 * Shared NebulaGraph batch nGQL writer used by both Flink and Lite runtimes.
 */
@Slf4j
public class NebulaTopologyWriter implements AutoCloseable {

    private static final int BATCH_SIZE = 100;
    private static final String INSERT_VERTEX_SQL =
            "insert vertex service_node (name,type,attrs,namespace) values %s";
    private static final String UPSERT_EDGE_SQL =
            "insert edge call(lastRequestTime) values %s";
    private static final String EACH_UPSERT_EDGE_BODY = "\"%s\"->\"%s\":(%s)";

    private final NebulaGraphConfig config;
    private NebulaGraphClient nebulaGraphClient;

    public NebulaTopologyWriter(NebulaGraphConfig config) {
        this.config = config;
        this.nebulaGraphClient = null;
    }

    public NebulaTopologyWriter(NebulaGraphClient nebulaGraphClient) {
        this.config = null;
        this.nebulaGraphClient = nebulaGraphClient;
    }

    public void open() throws UnknownHostException {
        if (nebulaGraphClient != null) {
            return;
        }
        NebulaGraphClient client = NebulaGraphClient.builder()
                .nebulaGraphConfig(config)
                .build();
        client.init();
        this.nebulaGraphClient = client;
    }

    public void writeApplicationWindow(WindowApplicationDataModel window) {
        if (window == null) {
            return;
        }
        batchUpsertServiceVertices(window.getVertexDataModelSet());
        batchUpsertEdges(window.getEdgeDataModelSet());
    }

    public void writeApiEndpointWindow(WindowApiEndpointModel window) {
        if (window == null) {
            return;
        }
        batchUpsertApiEndpoints(window.getApiEndpointSets());
        batchUpsertEdges(window.getEdgeDataSets());
    }

    private void batchUpsertServiceVertices(Collection<VertexDataModel> vertices) {
        if (CollectionUtils.isEmpty(vertices)) {
            return;
        }
        for (List<VertexDataModel> chunk : Lists.partition(new ArrayList<>(vertices), BATCH_SIZE)) {
            StringJoiner body = new StringJoiner(",");
            for (VertexDataModel vertex : chunk) {
                if (vertex != null) {
                    body.add(vertex.toString());
                }
            }
            if (body.length() == 0) {
                continue;
            }
            String nGql = String.format(INSERT_VERTEX_SQL, body);
            log.info("batchUpsertVertex:{}", nGql);
            nebulaGraphClient.executeNGql(nGql);
        }
    }

    private void batchUpsertApiEndpoints(Set<ApiEndpointModel> endpoints) {
        if (CollectionUtils.isEmpty(endpoints)) {
            return;
        }
        for (ApiEndpointModel model : endpoints) {
            if (model == null) {
                continue;
            }
            String nGql = String.format(
                    "INSERT VERTEX api_endpoint(endpoint_id, type, service_name, attrs, namespace, lastRequestTime) "
                            + "VALUES \"%s\":(\"%s\", \"%s\", \"%s\", \"%s\", \"%s\", %d);",
                    model.getVid(),
                    escapeNgql(model.getEndpointId()),
                    escapeNgql(model.getType()),
                    escapeNgql(model.getServiceName()),
                    escapeNgql(model.getAttrs()),
                    escapeNgql(model.getNamespace()),
                    model.getLastRequestTime()
            );
            log.info("batchUpsertApiEndpoint:{}", nGql);
            nebulaGraphClient.executeNGql(nGql);
        }
    }

    private void batchUpsertEdges(Set<EdgeDataModel> edges) {
        if (CollectionUtils.isEmpty(edges)) {
            return;
        }
        long currentSecond = System.currentTimeMillis() / 1000;
        for (List<EdgeDataModel> chunk : Lists.partition(new ArrayList<>(edges), BATCH_SIZE)) {
            StringJoiner body = new StringJoiner(",");
            for (EdgeDataModel edge : chunk) {
                if (edge != null
                        && StringUtils.isNotBlank(edge.getStartVid())
                        && StringUtils.isNotBlank(edge.getEndVid())) {
                    body.add(String.format(EACH_UPSERT_EDGE_BODY, edge.getStartVid(), edge.getEndVid(), currentSecond));
                }
            }
            if (body.length() == 0) {
                continue;
            }
            String nGql = String.format(UPSERT_EDGE_SQL, body);
            log.info("batchUpsertEdge:{}", nGql);
            nebulaGraphClient.executeNGql(nGql);
        }
    }

    static String escapeNgql(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("\\", "\\\\").replace("\"", "\\\"").replace("'", "\\'");
    }

    @Override
    public void close() {
        if (nebulaGraphClient != null) {
            nebulaGraphClient.close();
        }
    }
}
