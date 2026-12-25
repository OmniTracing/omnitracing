package io.omnitracing.alerthub.handler;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.util.MessageContextUtil;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * @create 2024/1/17 11:37
 * @description
 */
public class TestMessageNotify {

    private ActiveIncident activeIncident;

    @Before
    public void setup() {
        String json = "{\n" +
                "  \"ackTime\": 0,\n" +
                "  \"aggMode\": \"r\",\n" +
                "  \"alertCnt\": 0,\n" +
                "  \"closeTime\": 0,\n" +
                "  \"datasourceId\": 2,\n" +
                "  \"description\": \"dubbo consumer avg time cost == 467ms\",\n" +
                "  \"groupId\": 1,\n" +
                "  \"hash\": \"6f07095e862b47f84a87ad2d1ba550902b777a00c6e8bd3ffe3ccc9a056d2923\",\n" +
                "  \"incidentId\": \"34123123\",\n" +
                "  \"labels\": {\n" +
                "    \"service_name\": \"auth-service\",\n" +
                "    \"namespace\": \"uat\",\n" +
                "    \"region\": \"gz\"\n" +
                "  },\n" +
                "  \"lastTime\": 1704867243,\n" +
                "  \"progress\": \"triggered\",\n" +
                "  \"recoverTime\": 0,\n" +
                "  \"severity\": \"Critical\",\n" +
                "  \"snoozedBefore\": 0,\n" +
                "  \"startTime\": 1704867243,\n" +
                "  \"status\": \"triggered\",\n" +
                "  \"title\": \"dubbo consumer avg time cost == 467ms\"\n" +
                "}";
        activeIncident = JSON.parseObject(json,ActiveIncident.class);
    }

    @Test
    public void testMessageContextUtil() {
        List<String> notifyUserList = Arrays.asList("test0","test1","test2");
        Map<String,String> extParam = MessageContextUtil.buildExtContentMap(activeIncident,notifyUserList);
        System.out.println(JSON.toJSONString(extParam));
    }
}
