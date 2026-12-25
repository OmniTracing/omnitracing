package io.omnitracing.flink.alerthub.cdc;

import io.omnitracing.flink.alerthub.cdc.udf.JsonToKeyValuesFunction;
import io.omnitracing.flink.alerthub.cdc.utils.PropConfigUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.api.java.utils.ParameterTool;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.table.api.EnvironmentSettings;
import org.apache.flink.table.api.bridge.java.StreamTableEnvironment;

import java.time.ZoneId;

/**
 * @create 2024/4/26 14:38
 * @description 基于flink cdc从MySQL将数据同步到es中
 */
@Slf4j
public class AlertEventMySQLToEsMain {

    public static void main(String[] args) throws Exception {
        ParameterTool parameterTool = PropConfigUtil.createParameterTool(args);
        // mysql-connector properties
        final String host = parameterTool.get("flink.cdc.mysql.host");
        final int mysqlPort = parameterTool.getInt("flink.cdc.mysql.port", 3363);
        final String database = parameterTool.get("flink.cdc.mysql.database");
        final String mysql_user = parameterTool.get("flink.cdc.mysql.user");
        final String mysql_pwd = parameterTool.get("flink.cdc.mysql.pwd");
        String mysql_connector_server_id = parameterTool.get("flink.cdc.mysql.server_id");
        String tableName = parameterTool.get("flink.cdc.mysql.table");
        String esHost = parameterTool.get("flink.cdc.es.host");
        String esUser = parameterTool.get("flink.cdc.es.user");
        String esPwd = parameterTool.get("flink.cdc.es.pwd");
        String esIndex = parameterTool.get("flink.cdc.es.index");
        int checkPointTime = parameterTool.getInt("flink.cdc.checkpoint.time",3000);
        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.getConfig().setGlobalJobParameters(parameterTool);
        StreamTableEnvironment tEnv = StreamTableEnvironment.create(env, EnvironmentSettings.newInstance().inStreamingMode().build());
        tEnv.createTemporarySystemFunction("jsonToKVs", JsonToKeyValuesFunction.class);
        tEnv.getConfig().setLocalTimeZone(ZoneId.of("Asia/Shanghai"));
        env.enableCheckpointing(checkPointTime);

        String sourceTableSql = buildMySQLSourceTableSQL(host, mysqlPort, database, tableName, mysql_user, mysql_pwd, mysql_connector_server_id);
        String sinkTableSql = buildEsSinkSQL(esHost, esIndex, esUser, esPwd);

        log.info("sourceTableSql: {}", sourceTableSql);
        log.info("sinkTableSql: {}", sinkTableSql);
        log.info("insert sql: {}", INSERT_INTO_ES);

        tEnv.executeSql(sourceTableSql);
        tEnv.executeSql(sinkTableSql);
        tEnv.executeSql(INSERT_INTO_ES);
        env.executeAsync("mysql-to-es");
    }

    public final static String INSERT_INTO_ES =
            "insert into es_hub_his_alert_events(" +
                    "id, groupId, datasourceId, title, description, alertId, hash, status, severity, eventTime, labels, createBy, createAt, " +
                    "updateBy,updateAt, deleted, datasourceType, startTime )" +
                    " select id, group_id, datasource_id, title, description, alert_id, hash, status, severity, event_time,  jsonToKVs(labels) as labels, create_by, create_at, " +
                    "update_by,update_at, deleted, datasource_type, start_time " +
                    " from hub_his_alert_events_source ";

    private static String buildEsSinkSQL(String esHost, String esIndex, String esUser, String esPwd) {
        String createEsSQL = String.format("CREATE TABLE es_hub_his_alert_events (" +
                "id BIGINT, " +
                "groupId BIGINT, " +
                "datasourceId BIGINT, " +
                "title STRING, " +
                "description STRING, " +
                "alertId STRING, " +
                "hash STRING, " +
                "status TINYINT, " +
                "severity TINYINT, " +
                "eventTime BIGINT, " +
                "labels ARRAY<ROW<key STRING, val STRING, labelType STRING>>, " +
                "createBy STRING, " +
                "createAt TIMESTAMP, " +
                "updateBy STRING, " +
                "updateAt TIMESTAMP, " +
                "deleted STRING, " +
                "datasourceType STRING, " +
                "startTime BIGINT, " +
                "PRIMARY KEY (id) NOT ENFORCED" +
                ") WITH (" +
                "    'connector' = 'elasticsearch-7', " +
                "    'hosts' = '%s'," +
                "    'index' = '%s'," +
                "    'username' = '%s'," +
                "    'password' = '%s'" +
                ")", esHost, esIndex, esUser, esPwd);
        System.out.println(createEsSQL);
        return createEsSQL;
    }


    private static String buildMySQLSourceTableSQL(String hostName, int port, String database, String mysqlTable, String mysqlUser, String mysqlPwd, String mysqlServerId) {
        String createMySQL = String.format(
                "CREATE TABLE hub_his_alert_events_source ( "
                        + "id BIGINT PRIMARY KEY, "
                        + "group_id BIGINT , "
                        + "datasource_id BIGINT , "
                        + "title STRING, "
                        + "description STRING , "
                        + "alert_id STRING , "
                        + "hash STRING, "
                        + "status TINYINT , "
                        + "severity TINYINT , "
                        + "event_time BIGINT ,"
                        + "labels STRING ,"
                        + "create_by STRING,"
                        + "create_at TIMESTAMP ,"
                        + "update_by STRING,"
                        + "update_at TIMESTAMP ,"
                        + "deleted STRING ,"
                        + "datasource_type STRING ,"
                        + "start_time BIGINT  "
                        + ") WITH ("
                        +
                        // 设置MySQL参数
                        // 更多参数可以参考官方文档：https://nightlies.apache.org/flink/flink-docs-release-1.15/zh/docs/connectors/table/jdbc/
                        "'connector' = 'mysql-cdc', " +
                        "'hostname' = '%s', " +
                        "'port' = '%s', " +
                        "'username' = '%s', " +
                        "'password' = '%s', " +
                        "'database-name' = '%s', " +
                        "'table-name' = '%s', " +
                        "'server-id' = '%s', " +
                        "'scan.startup.mode' = 'latest-offset', " +
                        "'debezium.skipped.operations' = 'd'," +
                        "'debezium.snapshot.locking.mode' = 'none' "
                        + ")",
                hostName, port, mysqlUser, mysqlPwd, database, mysqlTable, mysqlServerId);
        System.out.println(createMySQL);
        return createMySQL;
    }
}
