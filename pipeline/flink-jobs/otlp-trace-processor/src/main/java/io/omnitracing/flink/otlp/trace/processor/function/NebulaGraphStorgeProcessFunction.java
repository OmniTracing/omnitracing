package io.omnitracing.flink.otlp.trace.processor.function;

import com.google.common.collect.Lists;
import io.omnitracing.flink.otlp.trace.processor.model.nebulagraph.EdgeDataModel;
import io.omnitracing.flink.otlp.trace.processor.model.nebulagraph.TraceDataModel;
import io.omnitracing.flink.otlp.trace.processor.model.nebulagraph.VertexDataModel;
import io.omnitracing.flink.otlp.trace.processor.model.nebulagraph.WindowDataModel;
import com.vesoft.nebula.client.graph.NebulaPoolConfig;
import com.vesoft.nebula.client.graph.data.HostAddress;
import com.vesoft.nebula.client.graph.data.ResultSet;
import com.vesoft.nebula.client.graph.exception.IOErrorException;
import com.vesoft.nebula.client.graph.net.NebulaPool;
import com.vesoft.nebula.client.graph.net.Session;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.ProcessFunction;
import org.apache.flink.util.CollectionUtil;
import org.apache.flink.util.Collector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * @create 2024/11/11 11:49
 * @description 点处理逻辑
 */
@Slf4j
public class NebulaGraphStorgeProcessFunction extends ProcessFunction<WindowDataModel, TraceDataModel> {

    private final Logger logger = LoggerFactory.getLogger(NebulaGraphStorgeProcessFunction.class);

    private final static String UPSERT_EDGE_SQL = "insert edge call(lastRequestTime) values %s";
    private final static String EACH_UPSERT_EDGE_BODY = "\"%s\"->\"%s\":(%s)";
    private final static String INSERT_VERTEX_SQL = "insert vertex service_node (name,type,attrs,namespace) values %s";

    private Session session;
    private String nebulaGraphHost;
    private int nebulaGraphPort;
    private String nebulaGraphUser;
    private String nebulaGraphPwd;
    private String nebulaGraphSpace;

    public NebulaGraphStorgeProcessFunction(String nebulaGraphHost, int nebulaGraphPort, String nebulaGraphUser, String nebulaGraphPwd, String nebulaGraphSpace) {
        this.nebulaGraphHost = nebulaGraphHost;
        this.nebulaGraphPort = nebulaGraphPort;
        this.nebulaGraphUser = nebulaGraphUser;
        this.nebulaGraphPwd = nebulaGraphPwd;
        this.nebulaGraphSpace = nebulaGraphSpace;
    }

    @Override
    public void open(Configuration parameters) throws Exception {
        super.open(parameters);
        this.buildConnection();
    }

    @Override
    public void close() throws Exception {
        super.close();
        session.close();
    }

    @Override
    public void processElement(WindowDataModel inputWindowData, ProcessFunction<WindowDataModel, TraceDataModel>.Context ctx, Collector<TraceDataModel> out) throws Exception {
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
     * @throws IOErrorException
     */
    private void batchUpsertVertex(Collection<VertexDataModel> vertexDataModelCollection) throws IOErrorException {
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
            //底层会根据id自动做唯一限制
            String sql = String.format(INSERT_VERTEX_SQL, vertexSqlBody);
            log.info("batchUpsertVertex:{}", sql);
            ResultSet resultSet = session.execute(sql);
            if (!resultSet.isSucceeded()) {
                logger.error("error insert msg:" + resultSet.getErrorMessage());
            }
        }
    }

    /**
     * 点与点之间的边记录与更新最新调用时间
     *
     * @param edgeDataModels
     * @throws IOErrorException
     */
    private void batchUpsertEdge(Set<EdgeDataModel> edgeDataModels) throws IOErrorException {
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
            String sql = String.format(UPSERT_EDGE_SQL, stj);
            log.info("batchUpsertEdge:{}", sql);
            ResultSet resultSet = session.execute(sql);
            if (!resultSet.isSucceeded()) {
                log.error("error query result:{}", resultSet.getErrorMessage());
            }
        }
    }

    /**
     * 创建链接
     *
     * @throws Exception
     */
    private void buildConnection() throws Exception {
        NebulaPool pool = new NebulaPool();
        NebulaPoolConfig nebulaPoolConfig = new NebulaPoolConfig();
        nebulaPoolConfig.setMaxConnSize(100);
        List<HostAddress> addresses = Arrays.asList(new HostAddress(this.getNebulaGraphHost(), this.getNebulaGraphPort()));
        Boolean initResult = pool.init(addresses, nebulaPoolConfig);
        if (!initResult) {
            logger.error("pool init failed.");
            return;
        }
        session = pool.getSession(nebulaGraphUser, nebulaGraphPwd, true);
        session.execute("use " + nebulaGraphSpace);
    }

    public String getNebulaGraphHost() {
        return nebulaGraphHost;
    }

    public void setNebulaGraphHost(String nebulaGraphHost) {
        this.nebulaGraphHost = nebulaGraphHost;
    }

    public Integer getNebulaGraphPort() {
        return nebulaGraphPort;
    }

    public void setNebulaGraphPort(Integer nebulaGraphPort) {
        this.nebulaGraphPort = nebulaGraphPort;
    }

    public String getNebulaGraphUser() {
        return nebulaGraphUser;
    }

    public void setNebulaGraphUser(String nebulaGraphUser) {
        this.nebulaGraphUser = nebulaGraphUser;
    }

    public String getNebulaGraphPwd() {
        return nebulaGraphPwd;
    }

    public void setNebulaGraphPwd(String nebulaGraphPwd) {
        this.nebulaGraphPwd = nebulaGraphPwd;
    }
}
