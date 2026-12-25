package io.omnitracing.flink.jaeger.trace.processor.function.storage;

import com.google.common.collect.Lists;
import io.omnitracing.flink.jaeger.trace.processor.client.NebulaGraphClient;
import io.omnitracing.flink.jaeger.trace.processor.config.NebulaGraphConfig;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.ApiEndpointModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.EdgeDataModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.TraceDataModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApiEndpointModel;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.ProcessFunction;
import org.apache.flink.util.CollectionUtil;
import org.apache.flink.util.Collector;

import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;

/**
 * @create 2024/11/11 11:49
 * @description 方法维度-拓扑持久化
 */
@Slf4j
public class ApiEndpointToplogyStorgeProcessFunction extends ProcessFunction<WindowApiEndpointModel, TraceDataModel> {

    private final static String UPSERT_EDGE_SQL = "insert edge call(lastRequestTime) values %s";
    private final static String EACH_UPSERT_EDGE_BODY = "\"%s\"->\"%s\":(%s)";

    /**
     * nebula graph client
     */
    private NebulaGraphClient nebulaGraphClient;

    /**
     * nebula graph config
     */
    private NebulaGraphConfig config;

    public ApiEndpointToplogyStorgeProcessFunction(String nebulaGraphHost, int nebulaGraphPort, String nebulaGraphUser, String nebulaGraphPwd, String nebulaGraphSpace) {
        config = new NebulaGraphConfig();
        config.setHost(nebulaGraphHost);
        config.setPort(nebulaGraphPort);
        config.setUsername(nebulaGraphUser);
        config.setPassword(nebulaGraphPwd);
        config.setSpace(nebulaGraphSpace);
    }

    @Override
    public void open(Configuration parameters) throws UnknownHostException {
        nebulaGraphClient = NebulaGraphClient.builder()
                .nebulaGraphConfig(config)
                .build();
        nebulaGraphClient.init();
    }

    @Override
    public void processElement(WindowApiEndpointModel inputWindowData, ProcessFunction<WindowApiEndpointModel, TraceDataModel>.Context ctx, Collector<TraceDataModel> out) throws Exception {
        try {
            this.batchUpsertVertex(inputWindowData.getApiEndpointSets());
            this.batchUpsertEdge(inputWindowData.getEdgeDataSets());
        } catch (Exception e) {
            log.error("sink nebula process error", e);
        }
    }

    /**
     * 点与点之间的最新调用时间更新
     *
     * @param apiEndpointModelSet
     */
    private void batchUpsertVertex(Set<ApiEndpointModel> apiEndpointModelSet) {
        for (ApiEndpointModel model : apiEndpointModelSet) {
            String nGql = String.format(
                    "INSERT VERTEX api_endpoint(endpoint_id, type, service_name, attrs, namespace, lastRequestTime) " +
                            "VALUES \"%s\":(\"%s\", \"%s\", \"%s\", \"%s\", \"%s\", %d);",
                    model.getVid(),
                    escapeNgql(model.getEndpointId()),
                    escapeNgql(model.getType()),
                    escapeNgql(model.getServiceName()),
                    escapeNgql(model.getAttrs()),
                    escapeNgql(model.getNamespace()),
                    model.getLastRequestTime()
            );
            log.info("batchUpsertVertex:{}", nGql);
            nebulaGraphClient.executeNGql(nGql);
        }
    }

    /**
     * 边与边之间的最新调用时间更新
     *
     * @param edgeDataModels
     */
    private void batchUpsertEdge(Set<EdgeDataModel> edgeDataModels) {
        if (CollectionUtil.isNullOrEmpty(edgeDataModels)) {
            return;
        }
        List<EdgeDataModel> edgeDataModelsList = new ArrayList<>(edgeDataModels);
        List<List<EdgeDataModel>> edgeDataPartitionList = Lists.partition(edgeDataModelsList, 100);
        long currentSecond = System.currentTimeMillis() / 1000;
        for (List<EdgeDataModel> dataModels : edgeDataPartitionList) {
            StringJoiner stj = new StringJoiner(",");
            for (EdgeDataModel dataModel : dataModels) {
                if (StringUtils.isNotBlank(dataModel.getStartVid()) && StringUtils.isNotBlank(dataModel.getEndVid())) {
                    String eachEdgeSqlBody = String.format(EACH_UPSERT_EDGE_BODY, dataModel.getStartVid(), dataModel.getEndVid(), currentSecond);
                    stj.add(eachEdgeSqlBody);
                }
            }

            if (stj.length() == 0) {
                continue;
            }

            String nGql = String.format(UPSERT_EDGE_SQL, stj);
            log.info("batchUpsertEdge:{}", nGql);
            nebulaGraphClient.executeNGql(nGql);
        }
    }

    private static String escapeNgql(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("\\", "\\\\").replace("\"", "\\\"").replace("'", "\\'");
    }

    @Override
    public void close() {
        nebulaGraphClient.close();
    }

}
