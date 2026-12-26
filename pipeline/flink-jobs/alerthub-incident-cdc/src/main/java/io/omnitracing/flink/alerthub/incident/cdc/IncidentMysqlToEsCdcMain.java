package io.omnitracing.flink.alerthub.incident.cdc;

import io.omnitracing.flink.alerthub.incident.cdc.udf.ArrayAggFunction;
import io.omnitracing.flink.alerthub.incident.cdc.udf.JsonToKeyValuesFunction;
import io.omnitracing.flink.alerthub.incident.cdc.utils.PropConfigUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.api.java.utils.ParameterTool;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.table.api.EnvironmentSettings;
import org.apache.flink.table.api.StatementSet;
import org.apache.flink.table.api.bridge.java.StreamTableEnvironment;

import java.time.ZoneId;

/**
 * Flink 1.20 MySQL-CDC job joining {@code hub_his_incidents} and {@code hub_his_incident_responders} into ES.
 */
@Slf4j
public class IncidentMysqlToEsCdcMain {

    public static final String MYSQL_SOURCE =
            "CREATE TABLE mysql_his_incidents_table ("
                    + "id BIGINT, incident_id STRING, group_id BIGINT, group_name STRING, datasource_id BIGINT, "
                    + "title STRING, description STRING, `hash` STRING, severity TINYINT, status TINYINT, "
                    + "root_cause STRING, impact STRING, resolution STRING, progress STRING, start_time BIGINT, "
                    + "last_time BIGINT, recover_time BIGINT, ack_time BIGINT, close_time BIGINT, alert_cnt BIGINT, "
                    + "aggr_mode STRING, snoozed_before BIGINT, labels STRING, creator_id STRING, closer_id STRING, "
                    + "detail_url STRING, create_by STRING, create_at TIMESTAMP, update_by STRING, "
                    + "update_at TIMESTAMP, deleted CHAR, PRIMARY KEY (id) NOT ENFORCED"
                    + ") WITH ("
                    + "'connector' = 'mysql-cdc', 'hostname' = '%s', 'port' = '%d', 'username' = '%s', "
                    + "'password' = '%s', 'database-name' = '%s', 'table-name' = 'hub_his_incidents', "
                    + "'server-id' = '%s', 'server-time-zone' = '%s', 'scan.startup.mode' = '%s', "
                    + "'jdbc.properties.tinyInt1isBit' = 'false', "
                    + "'debezium.snapshot.locking.mode' = 'none', 'debezium.skipped.operations' = 'd')";

    public static final String MYSQL_INCIDENT_RESPONDERS =
            "CREATE TABLE mysql_his_incident_responders_table ("
                    + "id BIGINT, incident_id STRING, responder_id STRING, assigned_at BIGINT, ack_at BIGINT, "
                    + "create_by STRING, create_at TIMESTAMP, update_by STRING, update_at TIMESTAMP, "
                    + "deleted CHAR, PRIMARY KEY (id) NOT ENFORCED"
                    + ") WITH ("
                    + "'connector' = 'mysql-cdc', 'hostname' = '%s', 'port' = '%d', 'username' = '%s', "
                    + "'password' = '%s', 'database-name' = '%s', 'table-name' = 'hub_his_incident_responders', "
                    + "'server-id' = '%s', 'server-time-zone' = '%s', 'scan.startup.mode' = '%s', "
                    + "'jdbc.properties.tinyInt1isBit' = 'false', "
                    + "'debezium.skipped.operations' = 'd', 'debezium.snapshot.locking.mode' = 'none')";

    public static final String INCIDENTS_ES_INDEX =
            "CREATE TABLE es_incidents_table ("
                    + "id BIGINT, incidentId STRING, `hash` STRING, title STRING, description STRING, "
                    + "rootCause STRING, impact STRING, resolution STRING, severity TINYINT, status TINYINT, "
                    + "alertCnt BIGINT, groupId BIGINT, groupName STRING, datasourceId BIGINT, datasourceName STRING, "
                    + "progress STRING, aggMode STRING, startTime BIGINT, lastTime BIGINT, recoverTime BIGINT, "
                    + "closeTime BIGINT, snoozedBefore BIGINT, creatorId STRING, closerId STRING, "
                    + "labels ARRAY<ROW<`key` STRING, val STRING, labelType STRING>>, "
                    + "responders ARRAY<ROW<personId STRING, assignedAt BIGINT, ackAt BIGINT>>, "
                    + "deleted STRING, PRIMARY KEY (id) NOT ENFORCED"
                    + ") WITH ("
                    + "'connector' = 'elasticsearch-7', 'hosts' = '%s', 'index' = '%s'%s)";

    public static final String INSERT_INTO_ES =
            "insert into es_incidents_table("
                    + "id, incidentId, `hash`, title, description, rootCause, impact, resolution, severity, status, "
                    + "alertCnt, groupId, groupName, datasourceId, datasourceName, progress, aggMode, startTime, "
                    + "lastTime, recoverTime, closeTime, snoozedBefore, creatorId, closerId, labels, responders, deleted) "
                    + "select t1.id, t1.incident_id, `hash`, title, description, root_cause, impact, resolution, "
                    + "severity, status, alert_cnt, group_id, group_name, datasource_id, '', progress, aggr_mode, "
                    + "start_time, last_time, recover_time, close_time, snoozed_before, creator_id, closer_id, "
                    + "jsonToKVs(labels) as labels, t2.responders, t1.deleted "
                    + "from mysql_his_incidents_table t1 "
                    + "left join ("
                    + "select incident_id, arrayAgg(ROW(responder_id, assigned_at, ack_at)) as responders "
                    + "from mysql_his_incident_responders_table group by incident_id"
                    + ") t2 on t1.incident_id = t2.incident_id";

    public static void main(String[] args) throws Exception {
        ParameterTool params = PropConfigUtil.createParameterTool(args);
        String timezone = params.get("flink.cdc.mysql.timezone", "UTC");
        String startupMode = params.get("flink.cdc.mysql.startup.mode", "latest-offset");
        int checkpointMs = params.getInt("flink.cdc.checkpoint.time", 10000);

        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.getConfig().setGlobalJobParameters(params);
        env.enableCheckpointing(checkpointMs);

        StreamTableEnvironment tEnv = StreamTableEnvironment.create(
                env, EnvironmentSettings.newInstance().inStreamingMode().build());
        Configuration configuration = tEnv.getConfig().getConfiguration();
        configuration.setString("table.exec.state.ttl", "1d");
        tEnv.getConfig().setLocalTimeZone(ZoneId.of(timezone));
        tEnv.createTemporarySystemFunction("jsonToKVs", JsonToKeyValuesFunction.class);
        tEnv.createTemporarySystemFunction("arrayAgg", ArrayAggFunction.class);

        String host = get(params, "flink.cdc.mysql.host", "mysql.hostname", "mysql");
        int port = Integer.parseInt(get(params, "flink.cdc.mysql.port", "mysql.port", "3306"));
        String database = get(params, "flink.cdc.mysql.database", "mysql.database", "omnitracing");
        String user = get(params, "flink.cdc.mysql.user", "mysql.username", "omnitracing");
        String pwd = get(params, "flink.cdc.mysql.pwd", "mysql.password", "");
        String serverId1 = params.get("flink.cdc.mysql.incident.server_id", "5405-5408");
        String serverId2 = params.get("flink.cdc.mysql.incident.server_id_2", "5409-5412");

        tEnv.executeSql(String.format(MYSQL_SOURCE, host, port, user, pwd, database, serverId1, timezone, startupMode));
        tEnv.executeSql(String.format(MYSQL_INCIDENT_RESPONDERS, host, port, user, pwd, database, serverId2, timezone, startupMode));
        tEnv.executeSql(buildEsSinkSql(params));

        log.info("Submitting Incident CDC job (index={})",
                get(params, "flink.cdc.es.index", "es.index", "alerthub-incident"));
        StatementSet sts = tEnv.createStatementSet();
        sts.addInsertSql(INSERT_INTO_ES);
        sts.execute();
    }

    private static String buildEsSinkSql(ParameterTool params) {
        String esHost = get(params, "flink.cdc.es.host", "es.hosts", "http://elasticsearch:9200");
        String esUser = get(params, "flink.cdc.es.user", "es.username", "");
        String esPwd = get(params, "flink.cdc.es.pwd", "es.password", "");
        String esIndex = get(params, "flink.cdc.es.index", "es.index", "alerthub-incident");
        String authOptions = esUser.isBlank()
                ? ""
                : String.format(", 'username' = '%s', 'password' = '%s'", esUser, esPwd);
        return String.format(INCIDENTS_ES_INDEX, esHost, esIndex, authOptions);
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
