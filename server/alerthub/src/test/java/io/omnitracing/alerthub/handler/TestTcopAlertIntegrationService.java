package io.omnitracing.alerthub.handler;

import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.service.impl.integration.TcopAlertIntegrationServiceImpl;
import org.junit.Test;

/**
 * @date 2026/2/5
 * @description
 */
public class TestTcopAlertIntegrationService {

    @Test
    public void testAlertEvent() {
        String body = "{\"sessionId\":\"demo-session-1\",\"alarmStatus\":\"1\",\"alarmType\":\"metric\",\"alarmObjInfo\":{\"region\":\"ap-east\",\"namespace\":\"qce/cvm\",\"appId\":\"1000000001\",\"uin\":\"1000000001\",\"dimensions\":{\"deviceName\":\"node-1\",\"objId\":\"demo-obj-1\",\"objNames\":\"127.0.0.1#2660694\",\"unInstanceId\":\"ins-demo001\",\"AppId\":\"1000xxxxxx\",\"FileSystemId\":\"cfs-xxxx\",\"topicid\":\"topic-xxxx\",\"topicname\":\"topic-demo\"}},\"alarmPolicyInfo\":{\"policyId\":\"policy-demo\",\"policyType\":\"cvm_device\",\"policyName\":\"demo cpu alert\",\"policyTypeCName\":\"VM\",\"policyTypeEname\":\"\",\"conditions\":{\"metricName\":\"cpu_usage\",\"metricShowName\":\"CPU Usage\",\"calcType\":\">\",\"calcValue\":\"10\",\"currentValue\":\"14.783\",\"historyValue\":\"\",\"unit\":\"%\",\"calcUnit\":\"%\",\"period\":\"60\",\"periodNum\":\"1\",\"alarmNotifyType\":\"continuousAlarm\",\"alarmNotifyPeriod\":300},\"tag\":[],\"policyTags\":[{\"key\":\"biz\",\"value\":\"demo-biz\"},{\"key\":\"owner\",\"value\":\"demo-user\"}]},\"firstOccurTime\":\"2026-02-05 07:01:00\",\"durationTime\":13200,\"recoverTime\":\"0\",\"policyDetailURL\":\"https://example.com/policy/demo\",\"alertId\":\"demo-alert-1\",\"historyDetailURL\":\"https://example.com/history/demo\"}";
        TcopAlertIntegrationServiceImpl tcopAlertIntegrationService = new TcopAlertIntegrationServiceImpl();
        AlertEvent alertEvent = tcopAlertIntegrationService.integration("",body);
        System.out.println(alertEvent);
    }
}
