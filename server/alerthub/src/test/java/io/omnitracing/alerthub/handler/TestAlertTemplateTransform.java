package io.omnitracing.alerthub.handler;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.serializer.SerializerFeature;
import io.omnitracing.alerthub.util.transform.DataTransformer;
import io.omnitracing.alerthub.util.transform.TransformException;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.repository.domain.AlertTemplatePO;
import org.junit.Before;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

/**
 * @create 2024/1/17 15:23
 * @description 测试告警模版格式转换功能
 */
public class TestAlertTemplateTransform {


    private ActiveIncident errorLogIncident;
    private ActiveIncident mybatisIncident;
    private ActiveIncident httpIncident;
    private ActiveIncident tencentCloudIncident;

    @Before
    public void setup() {
        String errorLogIncidentJson = "{\"lastTime\":1706062495,\"recoverTime\":0,\"severity\":\"warning\",\"ackTime\":0,\"alertCnt\":1,\"groupId\":1,\"impact\":\"\",\"description\":\"2024-01-24 10:14:55.171 [DubboServerHandler-127.0.0.1:20880-thread-195] [b3ca4b2284cc6e0cf675c1902c854025] [demo-service_ex_sk0emqd4huts6l1g87e96qambbt8icim] [ERROR] [io.omnitracing.demo.DistributionFactory:178] 业务告警：示例业务已下线，异常数据(不影响业务)\",\"snoozedBefore\":0,\"aggMode\":\"n\",\"title\":\" 业务告警：示例业务已下线，异常数据(不影响业务)\",\"labels\":{\"processing_time\":\"2024-01-24 10:14:55\",\"cate\":\"ErrorLog\",\"host_ip\":\"127.0.0.1\",\"trace_id\":\"[DubboServerHandler-127.0.0.1:20880-thread-195]\",\"thread_id\":\"DubboServerHandler-127.0.0.1:20880-thread-195\",\"window_counter\":\"1\",\"datasource_id\":\"0\",\"log_path\":\"/data/applogs/distribution/distribute.log\",\"index_name\":\"distribution-service\"},\"groupName\":\"prometheus\",\"extTriggerDayOfWeek\":3,\"extTriggerTimeOfDay\":\"102510\",\"closeTime\":0,\"datasourceId\":0,\"rootCause\":\"\",\"progress\":\"triggered\",\"startTime\":1706062495,\"incidentId\":\"950e67c8d87d4999ab714cd08ba9a0ee\",\"hash\":\"22e3985806782bb27efdedbc249eb9bc7111406d5bfef36b2f4db0f7cf98085d\",\"status\":\"info\"}";
        errorLogIncident = JSON.parseObject(errorLogIncidentJson, ActiveIncident.class);
        String mybatisIncidentJSON = "{\"lastTime\":1705927623,\"recoverTime\":0,\"severity\":\"warning\",\"ackTime\":0,\"alertCnt\":1,\"groupId\":3,\"description\":\"触发值:100.7, 规则:sum by (statement_id,service_name) (rate(sql_execute_histogram_count{service_name=\\\"auth-service\\\",service_namespace=\\\"prod\\\"}[1m]))\\n> 100\",\"snoozedBefore\":0,\"aggMode\":\"n\",\"title\":\"Mybatis每秒并发量监控大于100次每秒\",\"labels\":{\"cluster\":\"metric_default\",\"datasource_id\":\"1\",\"group_name\":\"demo_group\",\"rule_name\":\"Mybatis每秒并发量监控大于100次每秒\",\"service_name\":\"auth-service\",\"trigger_value\":\"100.7\",\"rulename\":\"Mybatis每秒并发量监控大于100次每秒\",\"statement_id\":\"io.omnitracing.demo.AccountMapper.selectByExample\",\"prom_ql\":\"sum by (statement_id,service_name) (rate(sql_execute_histogram_count{service_name=\\\"auth-service\\\",service_namespace=\\\"prod\\\"}[1m]))\\n> 100\",\"rule_id\":\"54\",\"alertName\":\"mybatisStatementIdExecutePerSecond\",\"group_id\":\"3\",\"rule_prod\":\"metric\",\"ruleType\":\"mybatis\",\"rule_note\":\"\"},\"groupName\":\"n9e\",\"extTriggerDayOfWeek\":1,\"extTriggerTimeOfDay\":\"204704\",\"closeTime\":0,\"datasourceId\":1,\"progress\":\"triggered\",\"startTime\":1705927623,\"incidentId\":\"39d10a3f0881479781705b47a45d5f09\",\"hash\":\"c6d66e0ea9d29b01ac6f2aca0507f15df065baf933387aad5611529c4fa451f5\",\"status\":\"warning\"}";
        mybatisIncident = JSON.parseObject(mybatisIncidentJSON, ActiveIncident.class);
        //1706003152
        String httpIncidentJSON = "{\"lastTime\":1706008183,\"recoverTime\":0,\"severity\":\"warning\",\"ackTime\":0,\"alertCnt\":1,\"groupId\":3,\"description\":\"触发值:1569.13114, 规则:sum by(http_route,service_name) (rate(http_server_duration_sum{service_name=\\\"gateway-service\\\",service_namespace=\\\"prod\\\",http_route!=\\\"\\\"}[1m]) / \\nrate(http_server_duration_count{service_name=\\\"gateway-service\\\",service_namespace=\\\"prod\\\",http_route!=\\\"\\\"}[1m]))\\n> 1000\",\"snoozedBefore\":0,\"aggMode\":\"n\",\"title\":\"1分钟内HTTP请求平均耗时大于3000ms\",\"labels\":{\"cluster\":\"metric_default\",\"datasource_id\":\"1\",\"http_route\":\"/api/demo/qrcode/create\",\"group_name\":\"demo_group\",\"rule_name\":\"1分钟内HTTP请求平均耗时大于3000ms\",\"service_name\":\"gateway-service\",\"trigger_value\":\"1569.13114\",\"rulename\":\"1分钟内HTTP请求平均耗时大于3000ms\",\"prom_ql\":\"sum by(http_route,service_name) (rate(http_server_duration_sum{service_name=\\\"gateway-service\\\",service_namespace=\\\"prod\\\",http_route!=\\\"\\\"}[1m]) / \\nrate(http_server_duration_count{service_name=\\\"gateway-service\\\",service_namespace=\\\"prod\\\",http_route!=\\\"\\\"}[1m]))\\n> 1000\",\"rule_id\":\"53\",\"alertName\":\"httpRequestAvgCost\",\"group_id\":\"3\",\"rule_prod\":\"metric\",\"ruleType\":\"http\",\"rule_note\":\"\"},\"groupName\":\"n9e\",\"extTriggerDayOfWeek\":2,\"extTriggerTimeOfDay\":\"174553\",\"closeTime\":0,\"datasourceId\":1,\"progress\":\"triggered\",\"startTime\":1706003152,\"incidentId\":\"fc9b14a3de2e45fc863bd5b5f9332c7d\",\"hash\":\"4e8cec7cbedcdff4aea237b81633d413e716d27896aeb755940971ddc9e00590\",\"status\":\"warning\"}";
        httpIncident = JSON.parseObject(httpIncidentJSON, ActiveIncident.class);
        String tencentCloudIncidentJSON = "{\n" +
                "  \"lastTime\": 1708602125,\n" +
                "  \"recoverTime\": 0,\n" +
                "  \"ackTime\": 0,\n" +
                "  \"alertCnt\": 1,\n" +
                "  \"groupId\": 3,\n" +
                "  \"snoozedBefore\": 0,\n" +
                "  \"aggMode\": \"r\",\n" +
                "  \"title\": \"【mock数据请忽略】研发部-DemoApp-cdb告警策略\",\n" +
                "  \"labels\": {\n" +
                "    \"periodNum\": \"5\",\n" +
                "    \"period\": \"60\",\n" +
                "    \"unit\": \"%\",\n" +
                "    \"metricName\": \"cpu_use_rate\",\n" +
                "    \"alarmNotifyPeriod\": \"300\",\n" +
                "    \"calcType\": \">\",\n" +
                "    \"historyValue\": \"\",\n" +
                "    \"metricShowName\": \"CPU利用率\",\n" +
                "    \"alarmNotifyType\": \"continuousAlarm\",\n" +
                "    \"calcUnit\": \"%\",\n" +
                "    \"currentValue\": \"8.269\",\n" +
                "    \"calcValue\": \"5\"\n" +
                "  },\n" +
                "  \"groupName\": \"公共支持组\",\n" +
                "  \"extTriggerDayOfWeek\": 4,\n" +
                "  \"extTriggerTimeOfDay\": \"203011\",\n" +
                "  \"closeTime\": 0,\n" +
                "  \"datasourceId\": 9,\n" +
                "  \"progress\": \"triggered\",\n" +
                "  \"startTime\": 1708621260000,\n" +
                "  \"incidentId\": \"e924236ffc0a4ee29e06feb929b5c0ea\",\n" +
                "  \"hash\": \"557800b0703167412cd2966511129fa302e2cbea7b42d1cedfc3b85fa4510fa0\",\n" +
                "  \"status\": \"warning\"\n" +
                "}";
        tencentCloudIncident = JSON.parseObject(tencentCloudIncidentJSON,ActiveIncident.class);
    }

    @Test
    public void testTencentCloudRule() throws TransformException {
        String rule="#set($elem = $exchange.jsonpath('$'))\n" +
                "#if(true && (($!elem.datasourceId==9)))true #stop #end";
        String result = DataTransformer.evaluate(JSON.toJSONString(tencentCloudIncident),rule,new HashMap<>());
        System.out.println(result);
    }

    @Test
    public void testColorTransform() throws TransformException {
        String rule = "#set($elem=$exchange.jsonpath('$'))\n" +
                "#set($duration=$!elem.lastTime-$!elem.startTime)\n" +
                "#set($description=$!elem.description)\n" +
                "#set($title=$!elem.title)\n" +
                "#set($severity=$!elem.severity)\n" +
                "\n" +
                "**可观测平台-Http指标告警** \n" +
                ">**标题:** $!String.replaceAll($title,'\"','\\\"') \n" +
                ">**描述:** <font color=\"warning\">$!String.replaceAll($description,'\"','\\\"') </font> \n" +
                "#if($severity.equals('info'))\n" +
                "**异常等级:** <font color=\"info\">提示</font> \n" +
                "#elseif($severity.equals('warning'))\n" +
                "**异常等级:** <font color=\"warning\">警告</font> \n" +
                "#elseif($severity.equals('critical')) \n" +
                "**异常等级:** <font color=\"red\">严重</font> \n" +
                "#end\n" +
                "**服务名称:** <font color=\"blue\">$!elem.labels.service_name</font> \n" +
                "**接口地址:** <font color=\"blue\">$!elem.labels.http_route </font> \n" +
                "**当前数值:** $!elem.labels.trigger_value\n" +
                "#if($!duration < 300)\n" +
                "**持续时间:** $!duration 秒 \n" +
                "#else\n" +
                "<font color=\"red\">**持续时间:** $!duration 秒 </font> \n" +
                "#end \n" +
                "**触发时间:** $!Date.formatNow('yyyy-MM-dd HH:mm:ss') \n" +
                "**分派环节**  环节#$!elem.alertLevel  \n" +
                "**查看详情:** [点击跳转](https://example.com/incident) \n" +
                "**告警负责人:** <font color=\"blue\">$!elem.receiver</font>";
        String result = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(httpIncident), rule, new HashMap<>()));
        System.out.println(result);

    }


    @Test
    public void testTimeTransformRule() throws TransformException {
        String rule = "#set($elem=$exchange.jsonpath('$'))\n" +
                "#set($duration=$!elem.lastTime-$!elem.startTime)\n" +
                "#set($duration_hours=$duration/3600)\n" +
                "#set($duration_minute=($duration - $duration_hours*3600)/60)\n" +
                "#set($duration_seconds=$duration - $duration_hours*3600 - $duration_minute * 60)\n" +
                "\n" +
                "耗时：$duration_hours小时$duration_minute分钟$duration_seconds秒\n" +
                "\n" +
                "#set($description=$!elem.description)\n" +
                "#set($title=$!elem.title)\n" +
                "#set($severity=$!elem.severity)\n" +
                "\n" +
                "**可观测平台-Http指标告警** \n" +
                ">**标题:** $!String.replaceAll($title,'\"','\\\"') \n" +
                ">**描述:** <font color=\"warning\">$!String.replaceAll($description,'\"','\\\"') </font> \n" +
                "#if($severity.equals('info'))\n" +
                "**异常等级:** <font color=\"info\">提示</font> \n" +
                "#elseif($severity.equals('warning'))\n" +
                "**异常等级:** <font color=\"warning\">警告</font> \n" +
                "#elseif($severity.equals('critical')) \n" +
                "**异常等级:** <font color=\"red\">严重</font> \n" +
                "#end\n" +
                "**服务名称:** <font color=\"blue\">$!elem.labels.service_name</font> \n" +
                "**接口地址:** <font color=\"blue\">$!elem.labels.http_route </font> \n" +
                "**当前数值:** $!elem.labels.trigger_value\n" +
                "#if($!duration < 60)\n" +
                "**持续时间:** $!duration 秒 \n" +
                "#else\n" +
                "**持续时间:** <font color=\"red\">#if($!duration_hours > 0)$!duration_hours小时#end#if($!duration_minute > 0)$!duration_minute分#end#if($!duration_seconds > 0)$duration_seconds秒#end</font> \n" +
                "#end \n" +
                "**触发时间:** $!Date.formatNow('yyyy-MM-dd HH:mm:ss') \n" +
                "**分派环节**  环节#$!elem.alertLevel  \n" +
                "**查看详情:** [点击跳转](https://example.com/incident) \n" +
                "**告警负责人:** <font color=\"blue\">$!elem.receiver</font>";
        String result = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(httpIncident), rule, new HashMap<>()));
        System.out.println(result);
    }


    @Test
    public void testErrorLogAlertTransform() throws TransformException {
        String rule = "#set($elem=$exchange.jsonpath('$'))\n" +
                "#set($duration=$!elem.lastTime-$!elem.startTime)\n" +
                "#set($description=$!elem.description)\n" +
                "#set($title=$!elem.title)\n" +
                "#set($severity=$!elem.severity)\n" +
                "\n" +
                "**可观测平台-日志告警** \n" +
                ">**标题:** $!String.replaceAll($title,'\"','\\\"') \n" +
                ">**描述:** <font color=\"warning\">$!String.replaceAll($description,'\"','\\\"') </font> \n" +
                "#if($severity.equals('info'))\n" +
                "**异常等级:** <font color=\"blue\">提示</font> \n" +
                "#elseif($severity.equals('warning'))\n" +
                "**异常等级:** <font color=\"warning\">警告</font> \n" +
                "#elseif($severity.equals('critical')) \n" +
                "**异常等级:** <font color=\"red\">严重</font> \n" +
                "#end\n" +
                "**服务地址:** <font color=\"blue\">$!elem.labels.host_ip</font> \n" +
                "**日志traceId:** <font color=\"blue\">$!elem.labels.trace_id </font> \n" +
                "**15分钟发生数量:** $!elem.labels.window_counter \n" +
                "**服务名称:** $!elem.labels.index_name\n" +
                "**触发时间:** $!Date.formatNow('yyyy-MM-dd HH:mm:ss') \n" +
                "**分派环节**  环节#$!elem.alertLevel  \n" +
                "**查看详情:** [点击跳转](https://example.com/alert-rules) \n" +
                "**告警负责人:** <font color=\"blue\"> $!elem.receiver </font>";
        System.out.println(rule);
        AlertTemplatePO alertTemplatePO = new AlertTemplatePO();
        alertTemplatePO.setTransformRule(rule);
        System.out.println(JSON.toJSONString(alertTemplatePO));
        String result = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(errorLogIncident), rule, new HashMap<>()));
        System.out.println(result);
    }


    @Test
    public void testMyBatisTransform() throws TransformException {
        String rule = "#set($elem=$exchange.jsonpath('$'))\n" +
                "#set($duration=$!elem.lastTime-$!elem.startTime)\n" +
                "#set($description=$!elem.description)\n" +
                "#set($title=$!elem.title)\n" +
                "\n" +
                "**可观测平台-MyBatis指标告警** \\n\n" +
                "标题：$!String.replaceAll($title,'\"','\\\"') \\n\n" +
                "描述：<font color=\"warning\" >$!String.replaceAll($description,'\"','\\\"')</font> \\n\n" +
                "触发时间: $!Date.formatNow('yyyy-MM-dd HH:mm:ss')\n" +
                "当前数值: $!elem.labels.trigger_value\n" +
                "持续时间: $!duration 秒\n" +
                "服务名称: <font color=\"info\">$!serviceName</font>\n" +
                "statementId: <font color=\"blue\">$!elem.labels.statement_id </font> \n" +
                "查看详情: 点击跳转\n" +
                "异常等级: <font color=\\\"warning\\\">$!elem.severity</font> \n";
        System.out.println(rule);
        AlertTemplatePO alertTemplatePO = new AlertTemplatePO();
        alertTemplatePO.setTransformRule(rule);
        String result = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(mybatisIncident), rule, new HashMap<>()));
        System.out.println(result);

    }

    @Test
    public void testHttpTransform() throws TransformException {
        String rule = "" +
                "#set($elem=$exchange.jsonpath('$'))\n" +
                "#set($duration=$!elem.lastTime-$!elem.startTime)\n" +
                "#set($description=$!elem.description)\n" +
                "#set($title=$!elem.title)\n" +
                "#set($severity=$!elem.severity)\n" +
                "\n" +
                "**可观测平台-Http指标告警** \n" +
                ">**标题:** $!String.replaceAll($title,'\"','\\\"') \n" +
                ">**描述:** <font color=\"warning\">$!String.replaceAll($description,'\"','\\\"') </font> \n" +
                "#if($severity.equals('info'))\n" +
                "**异常等级:** <font color=\"info\">提示</font> \n" +
                "#elseif($severity.equals('warning'))\n" +
                "**异常等级:** <font color=\"warning\">警告</font> \n" +
                "#elseif($severity.equals('critical')) \n" +
                "**异常等级:** <font color=\"warning\">严重</font> \n" +
                "#end\n" +
                "**服务名称:** <font color=\"blue\">$!elem.labels.service_name</font> \n" +
                "**接口地址:** <font color=\"blue\">$!elem.labels.http_route </font> \n" +
                "**当前数值:** $!elem.labels.trigger_value \n" +
                "**持续时间:** $!duration 秒 \n" +
                "**触发时间:** $!Date.formatNow('yyyy-MM-dd HH:mm:ss') \n" +
                "**分派环节**  环节#$!elem.alertLevel  \n" +
                "**查看详情:** [点击跳转](https://example.com/alert-rules) \n" +
                "**告警负责人:** <font color=\"blue\"> @root </font> ";
        AlertTemplatePO alertTemplatePO = new AlertTemplatePO();
        alertTemplatePO.setTransformRule(rule);
        String result = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(httpIncident), rule, new HashMap<>()));
        System.out.println(result);
    }

}
