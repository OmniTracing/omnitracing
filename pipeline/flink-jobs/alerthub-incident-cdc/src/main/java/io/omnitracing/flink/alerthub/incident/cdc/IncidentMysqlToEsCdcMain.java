package io.omnitracing.flink.alerthub.incident.cdc;


import io.omnitracing.flink.alerthub.incident.cdc.udf.ArrayAggFunction;
import io.omnitracing.flink.alerthub.incident.cdc.udf.JsonToKeyValuesFunction;
import io.omnitracing.flink.alerthub.incident.cdc.utils.PropConfigUtil;
import org.apache.flink.api.java.utils.ParameterTool;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.table.api.EnvironmentSettings;
import org.apache.flink.table.api.StatementSet;
import org.apache.flink.table.api.bridge.java.StreamTableEnvironment;


public class IncidentMysqlToEsCdcMain {

    // 故障主表
    public final static String MYSQL_SOURCE =
            "CREATE TABLE mysql_his_incidents_table ( " +
                "id BIGINT, " +
                "incident_id STRING, " +
                "group_id BIGINT, " +
                "group_name STRING, " +
                "datasource_id BIGINT, " +
                "title STRING, " +
                "description STRING, " +
                "hash STRING, " +
                "severity TINYINT, " +
                "status TINYINT, " +
                "root_cause STRING, " +
                "impact STRING, " +
                "resolution STRING, " +
                "progress STRING, " +
                "start_time BIGINT, " +
                "last_time BIGINT, " +
                "recover_time BIGINT, " +
                "ack_time BIGINT, " +
                "close_time BIGINT, " +
                "alert_cnt BIGINT, " +          // 关联告警数  / TODO 关闭告警数
                "aggr_mode STRING, " +
                "snoozed_before BIGINT, " +
                "labels STRING, " +
                "creator_id STRING, " +
                "closer_id STRING, " +          // 关闭人  / TODO 认领人员 responders & 处理人员 assigned_to
                "detail_url STRING, " +
                "create_by STRING," +
                "create_at TIMESTAMP," +
                "update_by STRING," +
                "update_at TIMESTAMP," +
                "deleted CHAR," +
                "PRIMARY KEY (id) NOT ENFORCED" +
            ") WITH ( " +
            "'connector' = 'mysql-cdc', " +
            "'hostname' = '%s', " +
            "'port' = '%s', " +
            "'username' = '%s', " +
            "'password' = '%s', " +
            "'database-name' = '%s', " +
            "'table-name' = '%s', " +
            "'server-id' = '%s', " +
            "'scan.startup.mode' = 'latest-offset', " +
            "'debezium.snapshot.locking.mode' = 'none', " +
            "'debezium.skipped.operations' = 'd' " +
//            "'debezium-json.ignore-parse-errors' = 'true'" +
            ")";

    // 故障认领维表
    public final static String MYSQL_INCIDENT_RESPONDERS =
            "CREATE TABLE mysql_his_incident_responders_table (" +
                        "id BIGINT, " +
                        "incident_id STRING, " +
                        "responder_id STRING, " +
                        "assigned_at BIGINT, " +
                        "ack_at BIGINT, " +
                        "create_by STRING," +
                        "create_at TIMESTAMP," +
                        "update_by STRING," +
                        "update_at TIMESTAMP," +
                        "deleted CHAR," +
                        "PRIMARY KEY (id) NOT ENFORCED" +
                    ") WITH (" +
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
                        "'debezium.snapshot.locking.mode' = 'none' " +
                    ")";

    public final static String INCIDENTS_ES_INDEX =
            "CREATE TABLE es_incidents_table (" +
                "id BIGINT, " +
                "incidentId STRING, " +
                "hash STRING, " +
                "title STRING, " +
                "description STRING, " +
                "rootCause STRING, " +
                "impact STRING, " +
                "resolution STRING, " +
                "severity TINYINT, " +
                "status TINYINT, " +
                "alertCnt BIGINT, " +
                "groupId BIGINT, " +
                "groupName STRING, " +
                "datasourceId BIGINT, " +
                "datasourceName STRING, " +
                "progress STRING, " +
                "aggMode STRING, " +
                "startTime BIGINT, " +
                "lastTime BIGINT, " +
                "recoverTime BIGINT, " +
                "closeTime BIGINT, " +
                "snoozedBefore BIGINT, " +
                "creatorId STRING, " +
                "closerId STRING, " +
                "labels ARRAY<ROW<key STRING, val STRING, labelType STRING>>," +
                "responders ARRAY<ROW<personId STRING, assignedAt BIGINT, ackAt BIGINT>>," +
                "deleted STRING, " +
                "PRIMARY KEY (id) NOT ENFORCED" +
            ") WITH (" +
            "    'connector' = 'elasticsearch-7', " +
            "    'hosts' = '%s'," +
            "    'index' = '%s'," +
            "    'username' = '%s'," +
            "    'password' = '%s'" +
            ")";

    public final static String INSERT_INTO_ES =
            "insert into es_incidents_table(" +
                    "id, incidentId, hash, title, description, rootCause, impact, resolution, severity, status, alertCnt, groupId, groupName, " +
                    "datasourceId, datasourceName, progress, aggMode, startTime, lastTime, recoverTime, closeTime, snoozedBefore, creatorId, closerId, labels, " +
                    "responders, " +
                    "deleted) " +
            " select t1.id, t1.incident_id, hash, title, description, root_cause, impact, resolution, severity, status, alert_cnt, group_id, group_name, " +
                    "datasource_id, '', progress, aggr_mode, start_time, last_time, recover_time, close_time, snoozed_before, creator_id, closer_id, jsonToKVs(labels) as labels, " +
                    "t2.responders, " +
                    "t1.deleted " +
            " from mysql_his_incidents_table t1 " +
                    " left join (select incident_id, arrayAgg(ROW(responder_id, assigned_at, ack_at)) as responders from mysql_his_incident_responders_table group by incident_id) t2 on t1.incident_id = t2.incident_id ";

    public static void main(String[] args) throws Exception {

        ParameterTool parameterTool = PropConfigUtil.createParameterTool(args);

        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.getConfig().setGlobalJobParameters(parameterTool);

        StreamTableEnvironment tEnv = StreamTableEnvironment.create(env, EnvironmentSettings.newInstance().inStreamingMode().build());
        env.enableCheckpointing(10000);
        Configuration configuration = tEnv.getConfig().getConfiguration();
        // 核心配置：设置状态的过期时间为 1 天
        configuration.setString("table.exec.state.ttl", "1d");

        tEnv.createTemporarySystemFunction("jsonToKVs", JsonToKeyValuesFunction.class);
        tEnv.createTemporarySystemFunction("arrayAgg", ArrayAggFunction.class);

        // mysql-connector properties
        final String mysql_host = parameterTool.get("flink.cdc.mysql.host");
        final int mysql_port = parameterTool.getInt("flink.cdc.mysql.port", 3363);
        final String database = parameterTool.get("flink.cdc.mysql.database");
        final String mysql_user = parameterTool.get("flink.cdc.mysql.user");
        final String mysql_pwd = parameterTool.get("flink.cdc.mysql.pwd");

        String mysql_connector_server_id = parameterTool.get("flink.cdc.mysql.incident.server_id");
        String mysql_connector_server_id2 = parameterTool.get("flink.cdc.mysql.incident.server_id_2");

//        Random random = new Random();
//        mysql_connector_server_id = random.nextInt(10000) + "";

        tEnv.executeSql(String.format(MYSQL_SOURCE, mysql_host, mysql_port, mysql_user, mysql_pwd, database, "hub_his_incidents", mysql_connector_server_id));
        tEnv.executeSql(String.format(MYSQL_INCIDENT_RESPONDERS, mysql_host, mysql_port, mysql_user, mysql_pwd, database, "hub_his_incident_responders", mysql_connector_server_id2));

        // es-connector properties
        final String es_host = parameterTool.get("flink.cdc.es.host");
        final String es_user = parameterTool.get("flink.cdc.es.user");
        final String es_pwd = parameterTool.get("flink.cdc.es.pwd");
        final String es_index = parameterTool.get("flink.cdc.es.index");

        tEnv.executeSql(String.format(INCIDENTS_ES_INDEX, es_host, es_index, es_user, es_pwd));

        StatementSet sts = tEnv.createStatementSet();
        sts.addInsertSql(INSERT_INTO_ES);
        sts.execute();

        env.execute("mysql_cdc_es");
    }

}
