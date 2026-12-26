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
 * Flink 1.20 MySQL-CDC job syncing {@code hub_his_alert_events} to Elasticsearch.
 */
@Slf4j
public class AlertEventMySQLToEsMain {

    public static final String INSERT_INTO_ES =
            "insert into es_hub_his_alert_events("
                    + "id, groupId, datasourceId, title, description, alertId, `hash`, status, severity, eventTime, "
                    + "labels, createBy, createAt, updateBy, updateAt, deleted, datasourceType, startTime) "
                    + "select id, group_id, datasource_id, title, description, alert_id, `hash`, status, severity, "
                    + "event_time, jsonToKVs(labels) as labels, create_by, create_at, "
                    + "update_by, update_at, deleted, datasource_type, event_time "
                    + "from hub_his_alert_events_source";

    public static void main(String[] args) throws Exception {
        ParameterTool params = PropConfigUtil.createParameterTool(args);
        int checkPointTime = params.getInt("flink.cdc.checkpoint.time", 3000);
        String timezone = params.get("flink.cdc.mysql.timezone", "UTC");

        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.getConfig().setGlobalJobParameters(params);
        env.enableCheckpointing(checkPointTime);

        StreamTableEnvironment tEnv = StreamTableEnvironment.create(
                env, EnvironmentSettings.newInstance().inStreamingMode().build());
        tEnv.createTemporarySystemFunction("jsonToKVs", JsonToKeyValuesFunction.class);
        tEnv.getConfig().setLocalTimeZone(ZoneId.of(timezone));

        String sourceTableSql = buildMySQLSourceTableSQL(params, timezone);
        String sinkTableSql = buildEsSinkSQL(params);
        log.info("Creating CDC source and ES sink tables (index={})",
                get(params, "flink.cdc.es.index", "es.index", "alerthub-event"));

        tEnv.executeSql(sourceTableSql);
        tEnv.executeSql(sinkTableSql);
        tEnv.executeSql(INSERT_INTO_ES);
    }

    private static String buildEsSinkSQL(ParameterTool params) {
        String esHost = get(params, "flink.cdc.es.host", "es.hosts", "http://elasticsearch:9200");
        String esUser = get(params, "flink.cdc.es.user", "es.username", "");
        String esPwd = get(params, "flink.cdc.es.pwd", "es.password", "");
        String esIndex = get(params, "flink.cdc.es.index", "es.index", "alerthub-event");

        String authOptions = "";
        if (!esUser.isBlank()) {
            authOptions = String.format(", 'username' = '%s', 'password' = '%s'", esUser, esPwd);
        }
        return String.format(
                "CREATE TABLE es_hub_his_alert_events ("
                        + "id BIGINT, groupId BIGINT, datasourceId BIGINT, title STRING, description STRING, "
                        + "alertId STRING, `hash` STRING, status TINYINT, severity TINYINT, eventTime BIGINT, "
                        + "labels ARRAY<ROW<`key` STRING, val STRING, labelType STRING>>, "
                        + "createBy STRING, createAt TIMESTAMP, updateBy STRING, updateAt TIMESTAMP, "
                        + "deleted STRING, datasourceType STRING, startTime BIGINT, "
                        + "PRIMARY KEY (id) NOT ENFORCED"
                        + ") WITH ("
                        + "'connector' = 'elasticsearch-7', 'hosts' = '%s', 'index' = '%s'%s)",
                esHost, esIndex, authOptions);
    }

    private static String buildMySQLSourceTableSQL(ParameterTool params, String timezone) {
        String host = get(params, "flink.cdc.mysql.host", "mysql.hostname", "mysql");
        int port = Integer.parseInt(get(params, "flink.cdc.mysql.port", "mysql.port", "3306"));
        String database = get(params, "flink.cdc.mysql.database", "mysql.database", "omnitracing");
        String user = get(params, "flink.cdc.mysql.user", "mysql.username", "omnitracing");
        String pwd = get(params, "flink.cdc.mysql.pwd", "mysql.password", "");
        String table = params.get("flink.cdc.mysql.table", "hub_his_alert_events");
        String serverId = params.get("flink.cdc.mysql.server_id", "5401-5404");
        String startupMode = params.get("flink.cdc.mysql.startup.mode", "latest-offset");

        return String.format(
                "CREATE TABLE hub_his_alert_events_source ("
                        + "id BIGINT, group_id BIGINT, datasource_id BIGINT, title STRING, "
                        + "description STRING, alert_id STRING, `hash` STRING, status TINYINT, severity TINYINT, "
                        + "event_time BIGINT, labels STRING, create_by STRING, create_at TIMESTAMP, "
                        + "update_by STRING, update_at TIMESTAMP, deleted STRING, datasource_type STRING, "
                        + "PRIMARY KEY (id) NOT ENFORCED"
                        + ") WITH ("
                        + "'connector' = 'mysql-cdc', 'hostname' = '%s', 'port' = '%d', 'username' = '%s', "
                        + "'password' = '%s', 'database-name' = '%s', 'table-name' = '%s', 'server-id' = '%s', "
                        + "'server-time-zone' = '%s', 'scan.startup.mode' = '%s', "
                        + "'jdbc.properties.tinyInt1isBit' = 'false', "
                        + "'debezium.skipped.operations' = 'd', 'debezium.snapshot.locking.mode' = 'none')",
                host, port, user, pwd, database, table, serverId, timezone, startupMode);
    }

    private static String get(ParameterTool params, String primaryKey, String fallbackKey, String defaultVal) {
        String value = params.get(primaryKey);
        if (value != null && !value.isBlank()) {
            return value;
        }
        value = params.get(fallbackKey);
        return value != null && !value.isBlank() ? value : defaultVal;
    }
}
