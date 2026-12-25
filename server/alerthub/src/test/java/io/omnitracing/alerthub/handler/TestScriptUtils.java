package io.omnitracing.alerthub.handler;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import io.omnitracing.alerthub.util.transform.DataTransformer;
import io.omnitracing.alerthub.util.transform.TransformException;
import io.omnitracing.alerthub.util.AlertDispatchScriptUtils;
import io.omnitracing.alerthub.web.controller.req.AlertDispatcherRuleItemVO;
import io.omnitracing.alerthub.web.controller.req.DayOfWeekEditItemVO;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/**
 * @create 2024/1/3 14:33
 * @description
 */
public class TestScriptUtils {

    private List<DayOfWeekEditItemVO> dayOfWeekEditItemVOS = new ArrayList<>();

    private static String inputParam = "{\n" +
            "    \"lastTime\":1704079505,\n" +
            "    \"dayOfWeek\":0,\n" +
            "    \"recoverTime\":0,\n" +
            "    \"ackTime\":0,\n" +
            "    \"groupId\":2024,\n" +
            "    \"description\":\"cpu usage = 100%\",\n" +
            "    \"aggMode\":\"r\",\n" +
            "    \"title\":\"cpu usage = 100%\",\n" +
            "    \"closeTime\":0,\n" +
            "    \"datasourceId\":2,\n" +
            "    \"startTime\":1704079505,\n" +
            "    \"severity\":\"Critical\",\n" +
            "    \"alertCnt\":0,\n" +
            "    \"extTriggerDayOfWeek\":1,\n" +
            "    \"extTriggerTimeOfDay\":\"1110\",\n" +
            "    \"snoozedBefore\":0,\n" +
            "    \"labels\":{\n" +
            "        \"namespace\":\"uat\",\n" +
            "        \"strategyId\":\"1001\",\n" +
            "        \"region\":\"gz\",\n" +
            "        \"templateId\":\"1\",\n" +
            "        \"service_name\":\"auth-service\"\n" +
            "    },\n" +
            "    \"incidentId\":\"192131sadwq\",\n" +
            "    \"hash\":\"6f07095e862b47f84a87ad2d1ba550902b777a00c6e8bd3ffe3ccc9a056d2923\",\n" +
            "    \"status\":\"triggered\"\n" +
            "}";

    @Before
    public void init() {
        DayOfWeekEditItemVO item1 = new DayOfWeekEditItemVO();
        item1.setBeginTime("1100");
        item1.setEndTime("1200");
        item1.setDayOfWeek(Arrays.asList(1, 2, 3));
        DayOfWeekEditItemVO item2 = new DayOfWeekEditItemVO();
        item2.setBeginTime("1600");
        item2.setEndTime("1700");
        item2.setDayOfWeek(Arrays.asList(3, 7));
        dayOfWeekEditItemVOS.add(item1);
        dayOfWeekEditItemVOS.add(item2);
    }

    @Test
    public void testTrueWeekDate() {
        String inputParam = "{\n" +
                "    \"lastTime\":1704079505,\n" +
                "    \"dayOfWeek\":0,\n" +
                "    \"recoverTime\":0,\n" +
                "    \"ackTime\":0,\n" +
                "    \"groupId\":2024,\n" +
                "    \"description\":\"cpu usage = 100%\",\n" +
                "    \"aggMode\":\"r\",\n" +
                "    \"title\":\"cpu usage = 100%\",\n" +
                "    \"closeTime\":0,\n" +
                "    \"datasourceId\":2,\n" +
                "    \"startTime\":1704079505,\n" +
                "    \"severity\":\"Critical\",\n" +
                "    \"alertCnt\":0,\n" +
                "    \"extTriggerDayOfWeek\":1,\n" +
                "    \"extTriggerTimeOfDay\":\"1110\",\n" +
                "    \"snoozedBefore\":0,\n" +
                "    \"labels\":{\n" +
                "        \"namespace\":\"uat\",\n" +
                "        \"strategyId\":\"1001\",\n" +
                "        \"region\":\"gz\",\n" +
                "        \"templateId\":\"1\",\n" +
                "        \"service_name\":\"auth-service\"\n" +
                "    },\n" +
                "    \"incidentId\":\"192131sadwq\",\n" +
                "    \"hash\":\"6f07095e862b47f84a87ad2d1ba550902b777a00c6e8bd3ffe3ccc9a056d2923\",\n" +
                "    \"status\":\"triggered\"\n" +
                "}";

        JSONObject jsonObject = JSON.parseObject(inputParam);
        jsonObject.put("extTriggerDayOfWeek", 7);
        jsonObject.put("extTriggerTimeOfDay", "1610");
        String rule = AlertDispatchScriptUtils.buildDispatchScript(dayOfWeekEditItemVOS, null);
        System.out.println(rule);
        Assert.assertTrue(AlertDispatchScriptUtils.match(rule, jsonObject.toJSONString()));

        JSONObject jsonObject2 = JSON.parseObject(inputParam);
        jsonObject2.put("extTriggerDayOfWeek", 1);
        jsonObject2.put("extTriggerTimeOfDay", "1110");
        String rule2 = AlertDispatchScriptUtils.buildDispatchScript(dayOfWeekEditItemVOS, null);
        System.out.println(rule2);
        Assert.assertTrue(AlertDispatchScriptUtils.match(rule2, jsonObject2.toJSONString()));

    }


    @Test
    public void testFalseWeekDate() {
        JSONObject jsonObject = JSON.parseObject(inputParam);
        jsonObject.put("extTriggerDayOfWeek", 4);
        jsonObject.put("extTriggerTimeOfDay", "1610");
        String script1 = AlertDispatchScriptUtils.buildDispatchScript(dayOfWeekEditItemVOS, null);
        System.out.println(script1);
        Assert.assertFalse(AlertDispatchScriptUtils.match(script1, jsonObject.toJSONString()));

        JSONObject jsonObject2 = JSON.parseObject(inputParam);
        jsonObject2.put("extTriggerDayOfWeek", 7);
        jsonObject2.put("extTriggerTimeOfDay", "1510");
        String script2 = AlertDispatchScriptUtils.buildDispatchScript(dayOfWeekEditItemVOS, null);
        System.out.println(script2);
        Assert.assertFalse(AlertDispatchScriptUtils.match(script2, jsonObject2.toJSONString()));
    }

    @Test
    public void testAndCondition() {
        JSONObject jsonObject = JSON.parseObject(inputParam);
        jsonObject.put("dayOfWeek", 0);
        jsonObject.put("groupId", "2025");
        jsonObject.put("name", "jackson thunder is our");
        jsonObject.put("input", "api-server-182-ssasa");
        List<List<AlertDispatcherRuleItemVO>> ruleList = new ArrayList<>();
        List<AlertDispatcherRuleItemVO> list1 = new ArrayList<>();
        AlertDispatcherRuleItemVO rule1 = new AlertDispatcherRuleItemVO();
        rule1.setKey("groupId");
        rule1.setOperate("==");
        rule1.setValue(new String[]{"2024"});
        list1.add(rule1);

        AlertDispatcherRuleItemVO rule2 = new AlertDispatcherRuleItemVO();
        rule2.setKey("dayOfWeek");
        rule2.setOperate("==");
        rule2.setValue(new String[]{"0"});
        list1.add(rule2);

        List<AlertDispatcherRuleItemVO> list2 = new ArrayList<>();
        AlertDispatcherRuleItemVO rule3 = new AlertDispatcherRuleItemVO();
        rule3.setKey("name");
        rule3.setOperate("==");
        rule3.setValue(new String[]{"*thunder*"});
        list2.add(rule3);

        AlertDispatcherRuleItemVO rule4 = new AlertDispatcherRuleItemVO();
        rule4.setKey("input");
        rule4.setOperate("==");
        rule4.setValue(new String[]{"/api-server-\\d+-.*/"});
        list2.add(rule4);

        ruleList.add(list1);
        ruleList.add(list2);

        String script = AlertDispatchScriptUtils.buildDispatchScript(null, ruleList);
        System.out.println(script);
        Assert.assertTrue(AlertDispatchScriptUtils.match(script, jsonObject.toJSONString()));
    }

    @Test
    public void testEmptyDateList() {
        JSONObject jsonObject = JSON.parseObject(inputParam);
        jsonObject.put("extTriggerDayOfWeek", 3);
        jsonObject.put("extTriggerTimeOfDay", 1610);
        jsonObject.put("groupId", "pre-group");
        jsonObject.put("level", "1");
        List<List<AlertDispatcherRuleItemVO>> ruleList = new ArrayList<>();
        List<AlertDispatcherRuleItemVO> list2 = new ArrayList<>();
        AlertDispatcherRuleItemVO rule3 = new AlertDispatcherRuleItemVO();
        rule3.setKey("groupId");
        rule3.setOperate("==");
        rule3.setValue(new String[] {"pre-group"});
        list2.add(rule3);
        AlertDispatcherRuleItemVO rule4 = new AlertDispatcherRuleItemVO();
        rule4.setKey("level");
        rule4.setOperate("==");
        rule4.setValue(new String[]{"1"});
        list2.add(rule4);
        ruleList.add(list2);
        String script = AlertDispatchScriptUtils.buildDispatchScript(null, ruleList);
        boolean status = AlertDispatchScriptUtils.match(script, jsonObject.toJSONString());
        Assert.assertTrue(status);
    }

    @Test
    public void testEmptyDateListAndRuleList() {
        JSONObject jsonObject = JSON.parseObject(inputParam);
        jsonObject.put("extTriggerDayOfWeek", 3);
        jsonObject.put("extTriggerTimeOfDay", 1610);
        jsonObject.put("groupId", "pre-group");
        jsonObject.put("level", "1");
        String script = AlertDispatchScriptUtils.buildDispatchScript(null, null);
        System.out.println(script);
        boolean status = AlertDispatchScriptUtils.match(script, jsonObject.toJSONString());
        Assert.assertTrue(status);
    }

    @Test
    public void testContainsOperate() {
        JSONObject jsonObject = JSON.parseObject(inputParam);
        jsonObject.put("extTriggerDayOfWeek", 3);
        jsonObject.put("extTriggerTimeOfDay", 1610);
        jsonObject.put("groupId", "pre-group");
        jsonObject.put("level", "1");

        List<List<AlertDispatcherRuleItemVO>> ruleFinalList = new ArrayList<>();
        List<AlertDispatcherRuleItemVO> ruleList = new ArrayList<>();
        AlertDispatcherRuleItemVO rule = new AlertDispatcherRuleItemVO();
        rule.setKey("groupId");
        rule.setOperate("contains");
        rule.setValue(new String[]{"pre"});
        ruleList.add(rule);
        ruleFinalList.add(ruleList);
        String script = AlertDispatchScriptUtils.buildDispatchScript(null, ruleFinalList);
        System.out.println(script);
        boolean status = AlertDispatchScriptUtils.match(script, jsonObject.toJSONString());
        Assert.assertTrue(status);
    }

    @Test
    public void testContainsScript() throws TransformException {
        String rule = "" +
                "#set($elem = $exchange.jsonpath('$'))\n" +
                "#if(true &&  (($!elem.groupId.contains('pre'))))\n" +
                "true #stop #end";
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("groupId", "pre-group");
        String result = DataTransformer.evaluate(jsonObject.toJSONString(),rule,new HashMap<>());
        System.out.println(result);
    }

    @Test
    public void testMultiCondition() {
        JSONObject jsonObject = JSON.parseObject(inputParam);
        jsonObject.put("extTriggerDayOfWeek", 3);
        jsonObject.put("extTriggerTimeOfDay", 1610);
        jsonObject.put("env", "pre");
        jsonObject.put("level", "1");
        jsonObject.put("groupId", "test-group");
        List<List<AlertDispatcherRuleItemVO>> ruleList = new ArrayList<>();

        List<AlertDispatcherRuleItemVO> list1 = new ArrayList<>();
        AlertDispatcherRuleItemVO rule1 = new AlertDispatcherRuleItemVO();
        rule1.setKey("groupId");
        rule1.setOperate("==");
        rule1.setValue(new String[]{"test-group*","dev-group*"});
        list1.add(rule1);
        AlertDispatcherRuleItemVO rule2 = new AlertDispatcherRuleItemVO();
        rule2.setKey("level");
        rule2.setOperate("==");
        rule2.setValue(new String[]{"0","1"});
        list1.add(rule2);
        ruleList.add(list1);

        List<AlertDispatcherRuleItemVO> list2 = new ArrayList<>();
        AlertDispatcherRuleItemVO rule3 = new AlertDispatcherRuleItemVO();
        rule3.setKey("env");
        rule3.setOperate("==");
        rule3.setValue(new String[]{"pre,prod"});
        list2.add(rule3);
        AlertDispatcherRuleItemVO rule4 = new AlertDispatcherRuleItemVO();
        rule4.setKey("level");
        rule4.setOperate("==");
        rule4.setValue(new String[]{"1"});
        list2.add(rule4);
        ruleList.add(list2);

        String script = AlertDispatchScriptUtils.buildDispatchScript(dayOfWeekEditItemVOS, ruleList);
        System.out.println(script);
        boolean status = AlertDispatchScriptUtils.match(script, jsonObject.toJSONString());
        Assert.assertTrue(status);
    }

    @Test
    public void testRule() throws TransformException {
        JSONObject jsonObject = JSON.parseObject(inputParam);
        jsonObject.put("extTriggerDayOfWeek", 1);
        jsonObject.put("extTriggerTimeOfDay", 1121);
        jsonObject.put("env", "pre,prod");
        jsonObject.put("level", "10");
        jsonObject.put("groupId", "akshjkdtest-");
        String ruleContent =
                "#set($elem = $exchange.jsonpath('$'))\n" +
                "#if($!elem.extTriggerDayOfWeek==1 && $!elem.extTriggerTimeOfDay>1100 && $!elem.extTriggerTimeOfDay<1200 && ( (($!String.matches($!elem.groupId,'test.*') || $!elem.groupId=='dev-group') && ($!elem.level==0 || $!elem.level==1)) || (($!elem.env=='pre,prod') && ($!elem.level==10)) ) )true #stop #end\n" +
                "#if($!elem.extTriggerDayOfWeek==2 && $!elem.extTriggerTimeOfDay>1100 && $!elem.extTriggerTimeOfDay<1200 && ( (($!elem.groupId=='test-group' || $!elem.groupId=='dev-group') && ($!elem.level==0 || $!elem.level==1)) || (($!elem.env=='pre,prod') && ($!elem.level==1)) ) )true #stop #end\n" +
                "#if($!elem.extTriggerDayOfWeek==3 && $!elem.extTriggerTimeOfDay>1100 && $!elem.extTriggerTimeOfDay<1200 && ( (($!elem.groupId=='test-group' || $!elem.groupId=='dev-group') && ($!elem.level==0 || $!elem.level==1)) || (($!elem.env=='pre,prod') && ($!elem.level==1)) ) )true #stop #end\n" +
                "#if($!elem.extTriggerDayOfWeek==3 && $!elem.extTriggerTimeOfDay>1600 && $!elem.extTriggerTimeOfDay<1700 && ( (($!elem.groupId=='test-group' || $!elem.groupId=='dev-group') && ($!elem.level==0 || $!elem.level==1)) || (($!elem.env=='pre,prod') && ($!elem.level==1)) ) )true #stop #end\n" +
                "#if($!elem.extTriggerDayOfWeek==7 && $!elem.extTriggerTimeOfDay>1600 && $!elem.extTriggerTimeOfDay<1700 && ( (($!elem.groupId=='test-group' || $!elem.groupId=='dev-group') && ($!elem.level==0 || $!elem.level==1)) || (($!elem.env=='pre,prod') && ($!elem.level==1)) ) )true #stop #end\n" +
                        "false\n";
        System.out.println(ruleContent);
        String result = String.valueOf(DataTransformer.evaluate(jsonObject.toJSONString(), ruleContent, new HashMap<>()));
        System.out.println(result);
    }

    @Test
    public void testMatchScript() throws TransformException {
        String ruleContent = "#set($elem = $exchange.jsonpath('$'))\n" +
                "#if(true && (($!String.matches($!elem.labels.service_name,'.*test-server.*') ) ))true #stop #end";
        String input = "{\"lastTime\":1724066997,\"recoverTime\":0,\"severity\":\"warning\",\"ackTime\":0,\"alertCnt\":1,\"groupId\":3,\"description\":\"触发值:284.55202, 规则:sum by(interface, method) (rate(dubbo_provider_requests_total{service_name=\\\"auth-service\\\"}[1m]))> 100\",\"snoozedBefore\":0,\"aggMode\":\"r\",\"title\":\"Dubbo-RPC  passport单接口被调用QPS监控（测试中，忽略）\",\"labels\":{\"cluster\":\"metric_default\",\"cate\":\"metric\",\"datasource_id\":\"1\",\"method\":\"getByAccountId\",\"group_name\":\"公共支持组\",\"rule_name\":\"Dubbo-RPC  passport单接口被调用QPS监控（测试中，忽略）\",\"trigger_value\":\"284.55202\",\"rulename\":\"Dubbo-RPC  passport单接口被调用QPS监控（测试中，忽略）\",\"prom_ql\":\"sum by(interface, method) (rate(dubbo_provider_requests_total{service_name=\\\"auth-service\\\"}[1m]))> 100\",\"interface\":\"io.omnitracing.demo.IdentityFacade\",\"rule_id\":\"110\",\"group_id\":\"3\",\"rule_prod\":\"metric\",\"rule_note\":\"单个接口被调用监控，今日与昨日调用量同比波动大于200%\"},\"groupName\":\"公共支持组\",\"extTriggerDayOfWeek\":1,\"receivers\":[\"demo-user\"],\"extTriggerTimeOfDay\":\"192958\",\"closeTime\":0,\"datasourceId\":1,\"progress\":\"triggered\",\"startTime\":1724054037,\"incidentId\":\"d29ffa42d95e4b8eb9940beb373234d6\",\"hash\":\"cbaf1e25196f76ec3d6fd270115989b98dc21dd491b404f6a692d4f147d9e428\",\"status\":\"warning\"}";
        String result = String.valueOf(DataTransformer.evaluate(input, ruleContent, new HashMap<>()));
        System.out.println(result);
    }

    @Test
    //测试正则表达式效果
    public void testScriptMatches() {
        JSONObject jsonObject = JSON.parseObject(inputParam);
        jsonObject.put("extTriggerDayOfWeek", 1);
        jsonObject.put("extTriggerTimeOfDay", 1121);
        jsonObject.put("env", "pre,prod");
        jsonObject.put("level", "10");
        jsonObject.put("groupId", "akshjkdtest-");
    }

}
