package io.omnitracing.flink.jaeger.trace.processor.function.storage;

import com.google.common.collect.Lists;
import io.omnitracing.flink.jaeger.trace.processor.client.NebulaGraphClient;
import io.omnitracing.flink.jaeger.trace.processor.config.NebulaGraphConfig;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.EdgeDataModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.TraceDataModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.VertexDataModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApplicationDataModel;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.ProcessFunction;
import org.apache.flink.util.CollectionUtil;
import org.apache.flink.util.Collector;

import java.net.UnknownHostException;
import java.util.*;

/**
 * @create 2024/11/11 11:49
 * @description 应用维度-拓扑持久化
 */
@Slf4j
public class AppToplogyStorgeProcessFunction extends ProcessFunction<WindowApplicationDataModel, TraceDataModel> {

    private final static String UPSERT_EDGE_SQL = "insert edge call(lastRequestTime) values %s";
    private final static String EACH_UPSERT_EDGE_BODY = "\"%s\"->\"%s\":(%s)";
    private final static String INSERT_VERTEX_SQL = "insert vertex service_node (name,type,attrs,namespace) values %s";

    /**
     * nebula graph client
     */
    private NebulaGraphClient nebulaGraphClient;

    /**
     * nebula graph config
     */
    private NebulaGraphConfig config;

    public AppToplogyStorgeProcessFunction(String nebulaGraphHost, int nebulaGraphPort, String nebulaGraphUser, String nebulaGraphPwd, String nebulaGraphSpace) {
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
    public void processElement(WindowApplicationDataModel inputWindowData, ProcessFunction<WindowApplicationDataModel, TraceDataModel>.Context ctx, Collector<TraceDataModel> out) throws Exception {
        try {
            this.batchUpsertVertex(inputWindowData.getVertexDataModelSet());
            this.batchUpsertEdge(inputWindowData.getEdgeDataModelSet());
        } catch (Exception e) {
            log.error("sink nebula process error", e);
        }
    }

    /**
     * 如果不存在，则创建点
     *
     * @param vertexDataModelCollection
     */
    private void batchUpsertVertex(Collection<VertexDataModel> vertexDataModelCollection) {
        if (CollectionUtil.isNullOrEmpty(vertexDataModelCollection)) {
            return;
        }
        List<VertexDataModel> vertexDataModelList = new ArrayList<>(vertexDataModelCollection);
        List<List<VertexDataModel>> vertexDataPartitionList = Lists.partition(vertexDataModelList, 100);
        for (List<VertexDataModel> vertexDataModels : vertexDataPartitionList) {
            StringJoiner vertexSqlBody = new StringJoiner(",");
            for (VertexDataModel vertexDataModel : vertexDataModels) {
                vertexSqlBody.add(vertexDataModel.toString());
            }
            if (vertexSqlBody.length() == 0) {
                continue;
            }
            // 底层会根据id自动做唯一限制
            String nGql = String.format(INSERT_VERTEX_SQL, vertexSqlBody);
            log.info("batchUpsertVertex:{}", nGql);
            nebulaGraphClient.executeNGql(nGql);
        }
    }

    /**
     * 点与点之间的边记录与更新最新调用时间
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

    @Override
    public void close() {
        nebulaGraphClient.close();
    }
}
