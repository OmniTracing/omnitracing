package io.omnitracing.alerthub.service.impl.integration;

import io.omnitracing.alerthub.DatasourceEnum;
import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.service.AlertIntegrationService;
import io.omnitracing.alerthub.util.AlertIntegrationFactoryUtils;
import io.omnitracing.alerthub.util.JsonUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.time.DateUtils;
import org.checkerframework.checker.units.qual.N;
import org.springframework.stereotype.Service;

import java.text.ParseException;
import java.util.HashMap;
import java.util.Map;

/**
 * @create 2023/12/15 16:20
 */
@Service("zabbixAlertIntegrationService")
public class ZabbixAlertIntegrationServiceImpl extends AlertIntegrationService {

    @Override
    public AlertEvent integration(String key, String body) {
        if (StringUtils.isBlank(body)) {
            return null;
        }
//        String str = "当前状态:【告警】\n" +
//                "业务模块: {TRIGGER.HOSTGROUP.NAME}\n" +
//                "问题主机: {HOST.IP}\n" +
//                "问题时间: {EVENT.DATE}  {EVENT.TIME}\n" +
//                "问题描述: {EVENT.NAME}\n" +
//                "最近监控值: {ITEM.VALUE1}({ITEM.NAME1})\n";
//        System.out.println(str);
        String str = StringUtils.trim(body);
        String[] split = str.split("\\n");
        String status = null;
        String title = null;
        long groupId = 0L;
        String groupName = null;
        long startTime = 0L;
        long recoverTime = 0L;
        String host = null;
        String module = null;
        String url = null;

        // 标签
        Map<String, String> labels = new HashMap<>();

        for (int i = 0; i < split.length; i++) {
            String s = split[i];
            if (StringUtils.isBlank(s)) {
                continue;
            }
            if(s.contains(":")){
                labels.put(s.substring(0, s.indexOf(":")), s.substring(s.indexOf(":")));
            }
            if (i == 0) {
                status = s.contains("【恢复】") ? StatusEnum.OK.getCode() : StatusEnum.WARNING.getCode();
                recoverTime = s.contains("【恢复】") ? System.currentTimeMillis() : 0L;
//                alertEvent.setSeverity("");
                title = s;
            }
            if (s.startsWith("业务模块") || s.startsWith("模块:")) {
                // TODO 业务组映射
                groupId = 0L;
                groupName = "";
                module = s.substring(s.indexOf("模块:"));
            } else if (s.startsWith("问题主机")) {
                host = s.replaceAll("告警主机: ", "");
            } else if (s.startsWith("问题时间")) {
                try {
                    startTime = DateUtils.parseDate(s.replaceAll("问题时间: ", "").trim(), "yyyy-MM-dd HH:mm:ss").getTime();
                } catch (ParseException e) {
                    // TODO
                }
            } else if (s.startsWith("告警时间")) {
                try {
                    startTime = DateUtils.parseDate(s.replaceAll("告警时间: ", "").trim(), "yyyy-MM-dd HH:mm:ss").getTime();
                } catch (ParseException e) {
                    // TODO
                }
            } else if (s.startsWith("问题描述")) {

            } else if (s.startsWith("最近监控值")) {
                String value = s.substring(0, s.lastIndexOf("("));
                String name = s.substring(s.lastIndexOf("(") + 1, s.lastIndexOf(")"));
//                alertEvent.setAlertId()
            } else if (s.startsWith("详情请查询")) {
                url = s.replaceAll("详情请查询：", "");
            } else if (s.startsWith("当前状态")) {
                status = s.contains("【恢复】") ? StatusEnum.OK.getCode() : StatusEnum.WARNING.getCode();
                recoverTime = s.contains("【恢复】") ? System.currentTimeMillis() : 0L;
            } else {

            }
        }


//        labels.put("serviceName", module);
////        labels.put("region", object.getAlarmObjInfo().getRegion());
////        labels.put("namespace", object.getAlarmObjInfo().getNamespace());
//        labels.put("host", host);
//        labels.put("alert_url", url);
//        labels.put("serverity", "");
//        labels.put("detail", JsonUtils.toString(str));
//        labels.

        AlertEvent alertEvent = AlertEvent.builder()
                .withStartTime(startTime)
                .withDescription(str)
                .withStatus(status)
                .withRecoverTime(recoverTime)
                .withSeverity("")
                .withTitle(title)
                .withGroupId(groupId)
                .withGroupName(groupName)
                .build();
        return alertEvent;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        AlertIntegrationFactoryUtils.set(DatasourceEnum.ZABBIX.getCode(), this);
    }

//    当前状态:【告警】
//    业务模块: {TRIGGER.HOSTGROUP.NAME}
//    问题主机: {HOST.IP}
//    问题时间: {EVENT.DATE}  {EVENT.TIME}
//    问题描述: {EVENT.NAME}
//    最近监控值: {ITEM.VALUE1}({ITEM.NAME1})
//
//    当前状态:【恢复】
//    业务模块: {TRIGGER.HOSTGROUP.NAME}
//    告警主机: {HOST.IP}
//    问题描述: {EVENT.NAME}
//    持续时间: {EVENT.AGE}
//    最近监控值: {ITEM.VALUE1}({ITEM.NAME1})


//    服务器基础告警-【告警】-【优先级高】
//
//    模块: {HOST.DESCRIPTION1}
//    告警主机: {HOST.NAME}
//    告警时间: {EVENT.DATE} {EVENT.TIME}
//    问题描述: {EVENT.NAME}
//    最近监控值: {ITEM.VALUE1}({ITEM.NAME1})
//
//    详情请查询：https://example.com/host/home/{HOST.NAME}
//
//    服务器基础告警-【恢复】-【优先级高】
//
//    模块: {HOST.DESCRIPTION1}
//    告警主机: {HOST.NAME}
//    持续时间: {EVENT.AGE}
//    问题描述: {EVENT.NAME}
//    最近监控值: {ITEM.VALUE1}({ITEM.NAME1})
//
//    详情请查询：https://example.com/host/home/{HOST.NAME}

    public static void main(String[] args) {
        String str = "    服务器基础告警-【恢复】\n" +
                "\n" +
                "    模块: [demo]->[platform]->[sample-service]\n" +
                "    告警主机: 127.0.0.1\n" +
                "    持续时间: 10m\n" +
                "    问题描述: 127.0.0.1 机器重启\n" +
                "    最近监控值: 00:44:51(System uptime)\n" +
                "\n" +
                "    详情请查询：https://example.com/host/home/127.0.0.1";
        // 标签
        String[] split = str.split("\\n");

        Map<String, String> labels = new HashMap<>();
        for (int i = 0; i < split.length; i++) {
            String s = split[i];
            if (StringUtils.isBlank(s)) {
                continue;
            }
            if (s.contains(":")) {
                labels.put(s.substring(0, s.indexOf(":")), s.substring(s.indexOf(":")));
            }
        }
        System.out.println(labels);
    }
}
