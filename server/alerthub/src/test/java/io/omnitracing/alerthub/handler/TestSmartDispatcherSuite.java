package io.omnitracing.alerthub.handler;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.util.transform.DataTransformer;
import io.omnitracing.alerthub.util.transform.TransformException;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

/**
 * @create 2024/2/20 19:25
 * @description 测试智能分派逻辑
 */
public class TestSmartDispatcherSuite {

    private String getTemplateRule = "#set($elem=$exchange.jsonpath('$'))\n" +
            "#if($!elem.labels.ruleType=='dubbo')" +
            "1" +
            "#elseif($!elem.labels.ruleType=='http')" +
            "2" +
            "#elseif($!elem.labels.ruleType=='jvm')" +
            "3" +
            "#elseif($!elem.labels.ruleType=='kafka')" +
            "4" +
            "#elseif($!elem.labels.ruleType=='mybatis')" +
            "5" +
            "#elseif($!elem.labels.cate=='error_log')" +
            "6" +
            " #else " +
            "7" +
            "#end";

    private String getIncidentTypeRule = "#set($elem=$exchange.jsonpath('$')) \n" +
            "#if($!elem.labels.ruleType=='dubbo')dubbo\n" +
            "#elseif($!elem.labels.ruleType=='http')http\n" +
            "#elseif($!elem.labels.ruleType=='jvm')jvm\n" +
            "#elseif($!elem.labels.ruleType=='kafka')kafka\n" +
            "#elseif($!elem.labels.ruleType=='mybatis')mybatis\n" +
            "#elseif($!elem.labels.cate=='error_log')error_log\n" +
            "#elseif($!elem.labels.datasourceType=='tencent_cms')tencent_cms" +
            "#end";

    private String getServiceNameRule = "#set($elem=$exchange.jsonpath('$'))\n" +
            "#if($!elem.labels.cate=='error_log')" +
            "$!elem.labels.index_name" +
            "#else" +
            "$!elem.labels.service_name" +
            "#end";

    private String getApiRule = "#set($elem=$exchange.jsonpath('$'))" +
            "#if($!elem.labels.ruleType=='dubbo')" +
            "$!elem.labels.interface#$!elem.labels.method" +
            "#elseif($!elem.labels.ruleType=='http')" +
            "$!elem.labels.http_route" +
            "#else" +
            "#end";

    private String getIpRule = "#set($elem=$exchange.jsonpath('$'))\n" +
            "#if($!elem.labels.ruleType=='dubbo')$!elem.labels.service_instance_id" +
            "#elseif($!elem.labels.ruleType=='http')$!elem.labels.service_instance_id" +
            "#elseif($!elem.labels.ruleType=='jvm')$!elem.labels.service_instance_id" +
            "#elseif($!elem.labels.ruleType=='kafka')$!elem.labels.service_instance_id" +
            "#elseif($!elem.labels.ruleType=='mybatis')$!elem.labels.service_instance_id" +
            "#elseif($!elem.labels.cate=='error_log')$!elem.labels.host_ip" +
            "#else" +
            "#end";

    private ActiveIncident errorLogIncident;
    private ActiveIncident mybatisIncident;
    private ActiveIncident httpIncident;
    private ActiveIncident dubboIncident;
    private ActiveIncident tencentCloudIncident;

    @Before
    public void setup() {
        String tencentCloudIncidentJson = "{\n" +
                "  \"lastTime\": 1708657832,\n" +
                "  \"recoverTime\": 0,\n" +
                "  \"ackTime\": 0,\n" +
                "  \"alertCnt\": 1,\n" +
                "  \"groupId\": 3,\n" +
                "  \"snoozedBefore\": 0,\n" +
                "  \"aggMode\": \"r\",\n" +
                "  \"title\": \"研发部-DemoApp-cdb告警策略\",\n" +
                "  \"labels\": {\n" +
                "    \"periodNum\": \"1\",\n" +
                "    \"period\": \"5\",\n" +
                "    \"metricName\": \"select_count\",\n" +
                "    \"metricShowName\": \"云数据库 查询数\",\n" +
                "    \"alarmNotifyType\": \"continuousAlarm\",\n" +
                "    \"calcUnit\": \"次/秒\",\n" +
                "    \"datasourceType\": \"tencent_cms\",\n" +
                "    \"unit\": \"次/秒\",\n" +
                "    \"alarmNotifyPeriod\": \"300\",\n" +
                "    \"calcType\": \">\",\n" +
                "    \"historyValue\": \"\",\n" +
                "    \"currentValue\": \"351\",\n" +
                "    \"calcValue\": \"100\"\n" +
                "  },\n" +
                "  \"groupName\": \"公共支持组\",\n" +
                "  \"extTriggerDayOfWeek\": 5,\n" +
                "  \"extTriggerTimeOfDay\": \"111033\",\n" +
                "  \"closeTime\": 0,\n" +
                "  \"progress\": \"triggered\",\n" +
                "  \"startTime\": 1708686570000,\n" +
                "  \"incidentId\": \"3daace52b5f249efbfaa9c73908063a4\",\n" +
                "  \"hash\": \"cb3e3996432f3665c90617c5bac87fda72945f183b29d81c85dc188bd05b8dfc\",\n" +
                "  \"status\": \"warning\"\n" +
                "}";
        tencentCloudIncident = JSON.parseObject(tencentCloudIncidentJson, ActiveIncident.class);
        String errorLogIncidentJson = "{\"lastTime\":1708678388,\"recoverTime\":0,\"severity\":\"info\",\"ackTime\":0,\"alertCnt\":1,\"groupId\":3,\"description\":\"2024-02-23 16:53:08.766 [DubboServerHandler-127.0.0.1:20824-thread-198] [tme_invest_operations_in_f66170d7c92f4a0dafd1cd380cb2562d] [ERROR] [com.tcd.infra.message.aop.FrequencyAnnotationAop:173] 频次校验异常，不影响业务\\njava.lang.IllegalStateException: No node\",\"snoozedBefore\":0,\"aggMode\":\"r\",\"title\":\" 频次校验异常，不影响业务\",\"labels\":{\"cate\":\"error_log\",\"host_ip\":\"127.0.0.1\",\"finger_print\":\"f32bff0c6a91988ccfde441a60649edf07bc3fa36f84b78f0a6aa5d1891b26a1\",\"window_counter\":\"1\",\"datasource_id\":\"0\",\"log_path\":\"/data/applogs/common-message/infra-message.log\",\"error_location\":\"Assert.java:73\",\"index_name\":\"common-message\"},\"groupName\":\"公共支持组\",\"extTriggerDayOfWeek\":5,\"extTriggerTimeOfDay\":\"165315\",\"closeTime\":0,\"datasourceId\":0,\"progress\":\"triggered\",\"startTime\":1708678388,\"incidentId\":\"99256893039a4ad2974f3089e83ef6ee\",\"hash\":\"f32bff0c6a91988ccfde441a60649edf07bc3fa36f84b78f0a6aa5d1891b26a1\",\"status\":\"alert\"}";
        errorLogIncident = JSON.parseObject(errorLogIncidentJson, ActiveIncident.class);
        String mybatisIncidentJSON = "{\"lastTime\":1705927623,\"recoverTime\":0,\"severity\":\"warning\",\"ackTime\":0,\"alertCnt\":1,\"groupId\":3,\"description\":\"触发值:100.7, 规则:sum by (statement_id,service_name) (rate(sql_execute_histogram_count{service_name=\\\"auth-service\\\",service_namespace=\\\"prod\\\"}[1m]))\\n> 100\",\"snoozedBefore\":0,\"aggMode\":\"n\",\"title\":\"Mybatis每秒并发量监控大于100次每秒\",\"labels\":{\"cluster\":\"metric_default\",\"datasource_id\":\"1\",\"group_name\":\"demo_group\",\"rule_name\":\"Mybatis每秒并发量监控大于100次每秒\",\"service_name\":\"auth-service\",\"trigger_value\":\"100.7\",\"rulename\":\"Mybatis每秒并发量监控大于100次每秒\",\"statement_id\":\"io.omnitracing.demo.AccountMapper.selectByExample\",\"prom_ql\":\"sum by (statement_id,service_name) (rate(sql_execute_histogram_count{service_name=\\\"auth-service\\\",service_namespace=\\\"prod\\\"}[1m]))\\n> 100\",\"rule_id\":\"54\",\"alertName\":\"mybatisStatementIdExecutePerSecond\",\"group_id\":\"3\",\"rule_prod\":\"metric\",\"ruleType\":\"mybatis\",\"rule_note\":\"\"},\"groupName\":\"n9e\",\"extTriggerDayOfWeek\":1,\"extTriggerTimeOfDay\":\"204704\",\"closeTime\":0,\"datasourceId\":1,\"progress\":\"triggered\",\"startTime\":1705927623,\"incidentId\":\"39d10a3f0881479781705b47a45d5f09\",\"hash\":\"c6d66e0ea9d29b01ac6f2aca0507f15df065baf933387aad5611529c4fa451f5\",\"status\":\"warning\"}";
        mybatisIncident = JSON.parseObject(mybatisIncidentJSON, ActiveIncident.class);
        //1706003152
        String httpIncidentJSON = "{\"lastTime\":1706008183,\"recoverTime\":0,\"severity\":\"warning\",\"ackTime\":0,\"alertCnt\":1,\"groupId\":3,\"description\":\"触发值:1569.13114, 规则:sum by(http_route,service_name) (rate(http_server_duration_sum{service_name=\\\"gateway-service\\\",service_namespace=\\\"prod\\\",http_route!=\\\"\\\"}[1m]) / \\nrate(http_server_duration_count{service_name=\\\"gateway-service\\\",service_namespace=\\\"prod\\\",http_route!=\\\"\\\"}[1m]))\\n> 1000\",\"snoozedBefore\":0,\"aggMode\":\"n\",\"title\":\"1分钟内HTTP请求平均耗时大于3000ms\",\"labels\":{\"cluster\":\"metric_default\",\"datasource_id\":\"1\",\"http_route\":\"/api/demo/qrcode/create\",\"group_name\":\"demo_group\",\"rule_name\":\"1分钟内HTTP请求平均耗时大于3000ms\",\"service_name\":\"gateway-service\",\"trigger_value\":\"1569.13114\",\"rulename\":\"1分钟内HTTP请求平均耗时大于3000ms\",\"prom_ql\":\"sum by(http_route,service_name) (rate(http_server_duration_sum{service_name=\\\"gateway-service\\\",service_namespace=\\\"prod\\\",http_route!=\\\"\\\"}[1m]) / \\nrate(http_server_duration_count{service_name=\\\"gateway-service\\\",service_namespace=\\\"prod\\\",http_route!=\\\"\\\"}[1m]))\\n> 1000\",\"rule_id\":\"53\",\"alertName\":\"httpRequestAvgCost\",\"group_id\":\"3\",\"rule_prod\":\"metric\",\"ruleType\":\"http\",\"rule_note\":\"\"},\"groupName\":\"n9e\",\"extTriggerDayOfWeek\":2,\"extTriggerTimeOfDay\":\"174553\",\"closeTime\":0,\"datasourceId\":1,\"progress\":\"triggered\",\"startTime\":1706003152,\"incidentId\":\"fc9b14a3de2e45fc863bd5b5f9332c7d\",\"hash\":\"4e8cec7cbedcdff4aea237b81633d413e716d27896aeb755940971ddc9e00590\",\"status\":\"warning\"}";
        httpIncident = JSON.parseObject(httpIncidentJSON, ActiveIncident.class);
        String dubboIncidentJSON = "{\"lastTime\":1708410356,\"recoverTime\":0,\"severity\":\"info\",\"ackTime\":0,\"alertCnt\":1,\"groupId\":3,\"impact\":\"\",\"description\":\"触发值:94, 规则:(sum by(service_instance_id,service_name,interface,method) (rate(dubbo_provider_rt_milliseconds_histogram_sum{service_namespace=\\\"prod\\\",service_name=\\\"auth-service\\\"}[1m])))  / (sum by(service_instance_id,service_name,interface,method) (rate(dubbo_provider_rt_milliseconds_histogram_count{service_namespace=\\\"prod\\\",service_name=\\\"auth-service\\\"}[1m]))) > 1\",\"snoozedBefore\":0,\"aggMode\":\"r\",\"title\":\"Dubbo提供方接口耗时监控 (3000ms)\",\"labels\":{\"cluster\":\"metric_default\",\"datasource_id\":\"1\",\"method\":\"pageListAuthByGroup\",\"group_name\":\"公共支持组\",\"rule_name\":\"Dubbo提供方接口耗时监控 (3000ms)\",\"service_name\":\"auth-service\",\"trigger_value\":\"94\",\"rulename\":\"Dubbo提供方接口耗时监控 (3000ms)\",\"service_instance_id\":\"127.0.0.1\",\"prom_ql\":\"(sum by(service_instance_id,service_name,interface,method) (rate(dubbo_provider_rt_milliseconds_histogram_sum{service_namespace=\\\"prod\\\",service_name=\\\"auth-service\\\"}[1m])))  / (sum by(service_instance_id,service_name,interface,method) (rate(dubbo_provider_rt_milliseconds_histogram_count{service_namespace=\\\"prod\\\",service_name=\\\"auth-service\\\"}[1m]))) > 1\",\"interface\":\"io.omnitracing.demo.AuthorityFacade\",\"rule_id\":\"62\",\"alertName\":\"dubboProviderInstanceAvgCost\",\"group_id\":\"3\",\"rule_prod\":\"metric\",\"ruleType\":\"dubbo\",\"rule_note\":\"\"},\"groupName\":\"公共支持组\",\"extTriggerDayOfWeek\":2,\"extTriggerTimeOfDay\":\"142556\",\"closeTime\":1708409780,\"datasourceId\":1,\"rootCause\":\"\",\"progress\":\"closed\",\"startTime\":1708409754,\"incidentId\":\"262ee6a3087144fb86aec3ad8f9160bc\",\"hash\":\"152aee6f0199d28070f3b39929c2dfcd11973cf286716c2c2c93bfacc997d8d6\",\"status\":\"ok\"}";
        dubboIncident = JSON.parseObject(dubboIncidentJSON,ActiveIncident.class);
    }

    @Test
    public void testGetIncidentType() throws TransformException {
        System.out.println(getIncidentTypeRule);
        String incidentType = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(errorLogIncident), getIncidentTypeRule, new HashMap<>()));
        System.out.println(incidentType);
        String templateIdRule = "{\n" +
                "    \"log\": 1,\n" +
                "    \"default\": 3,\n" +
                "    \"dubbo\": 4,\n" +
                "    \"http\": 5,\n" +
                "    \"mybatis\": 6,\n" +
                "    \"kafka\": 7,\n" +
                "    \"jvm\": 8,\n" +
                "    \"tencent_cms\": 9\n" +
                "}";
        Map<String, Integer> templateRule = JSON.parseObject(templateIdRule, Map.class);
        int templateId = templateRule.get(incidentType);
        System.out.println(templateId);
    }

    @Test
    public void testGetLogTemplate() throws TransformException {
        System.out.println(getTemplateRule);
        String mybatisTemplateId = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(mybatisIncident), getTemplateRule, new HashMap<>()));
        System.out.println(mybatisTemplateId);
        Assert.assertTrue(mybatisTemplateId.equals("5"));
        String httpTemplateId = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(httpIncident), getTemplateRule, new HashMap<>()));
        System.out.println(httpTemplateId);
        Assert.assertTrue(httpTemplateId.equals("2"));
        String dubboTemplateId = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(dubboIncident), getTemplateRule, new HashMap<>()));
        System.out.println(dubboTemplateId);
        Assert.assertTrue(dubboTemplateId.equals("1"));
        String errorLogTemplateId = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(errorLogIncident), getTemplateRule, new HashMap<>()));
        System.out.println(errorLogTemplateId);
        Assert.assertTrue(errorLogTemplateId.trim().equals("6"));
    }

    @Test
    public void testGetIp() throws TransformException {
        System.out.println(getIpRule);
        String httpIp = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(httpIncident), getIpRule, new HashMap<>()));
        System.out.println(httpIp);
        String dubboIp = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(dubboIncident), getIpRule, new HashMap<>()));
        System.out.println(dubboIp);
    }


    @Test
    public void testGetServiceName() throws TransformException {
        System.out.println(getServiceNameRule);
        String httpServiceName = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(httpIncident), getServiceNameRule, new HashMap<>()));
        System.out.println(httpServiceName);
        String logIndexName = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(errorLogIncident), getServiceNameRule, new HashMap<>()));
        System.out.println(logIndexName);
    }

    @Test
    public void testGetApi() throws TransformException {
        System.out.println(getApiRule);
        String httpUrl = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(httpIncident), getApiRule, new HashMap<>()));
        System.out.println(httpUrl);
        String dubboUrl = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(dubboIncident), getApiRule, new HashMap<>()));
        System.out.println(dubboUrl);
        String errorLog = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(errorLogIncident), getApiRule, new HashMap<>()));
        System.out.println(errorLog);
    }

    @Test
    public void testGetTemplateRule() throws TransformException {
        System.out.println(getTemplateRule);
        String result = String.valueOf(DataTransformer.evaluate(JSON.toJSONString(mybatisIncident), getTemplateRule, new HashMap<>()));
        result = result.replaceAll("\\n", "").replaceAll(" ", "");
        System.out.println(result);
    }

}
