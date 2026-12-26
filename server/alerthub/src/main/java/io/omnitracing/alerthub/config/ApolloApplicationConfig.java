package io.omnitracing.alerthub.config;

import com.fasterxml.jackson.core.type.TypeReference;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.web.controller.resp.SelectionItemVO;
import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

/**
 * @create 2023/12/28 15:27
 * @description apollo配置映射类
 */
@Configuration
@Data
public class ApolloApplicationConfig {

    @Value("${email.alert.tenant:}")
    private String emailAlertTenant;

    @Value("${email.alert.title:}")
    private String emailAlertTitle;

    @Value("${email.template.format:}")
    private String emailTemplateFormat;

    @Value("${email.alert.template.id:}")
    private String emailAlertTemplateId;

    @Value("${email.alert.template.key:}")
    private String emailAlertTemplateKey;

    @Value("${sms.alert.template.id:}")
    private String smsAlertTemplateId;

    @Value("${sms.alert.default.phone:}")
    private String smsAlertDefaultPhone;

    @Value("${sms.alert.template.key:}")
    private String smsAlertTemplateKey;

    @Value("${robot.notify.url:}")
    private String defaultRobotNotifyUrl;

    private Map<String,String> robotNotifyUrlMap;

    @Value("${robot.notify.url.map:{}}")
    void injectRobotNotifyUrlMap(String json) {
        this.robotNotifyUrlMap = parseJson("robot.notify.url.map", json, new TypeReference<Map<String,String>>() { });
    }

    @Value("${robot.notify.card.btn.json:}")
    private String robotNotifyCardBtnJson;

    @Value("${robot.callback.token:}")
    private String robotCallbackToken;

    @Value("${robot.callback.encoding.aes.key:}")
    private String robotCallbackEncodingAESKey;

    @Value("${robot.callback.id.prefix:}")
    private String robotCallbackIdPrefix;

    @Value("${robot.alert.snooze.minute:120}")
    private Integer robotAlertSnoozeMinute;

    @Value("${alert.default.group.id:3}")
    private Long defaultGroupId;

    @Value("${alert.default.template.group.id:0}")
    private Long defaultTemplateGroupId;

    @Value("${alert.notify.enable:true}")
    private Boolean enableNotify;

    @Value("${alert.sms.notify.enable:true}")
    private Boolean enableSmsNotify;

    @Value("${alert.mail.notify.enable:true}")
    private Boolean enableMailNotify;

    @Value("${alert.robot.notify.enable:true}")
    private Boolean enableRobotNotify;

    @Value("${alert.phone.notify.enable:true}")
    private Boolean enablePhoneNotify;

    @Value("${alert.wechat.application.notify.enable:true}")
    private Boolean enableWechatApplicationNotify;

    // Project header name; defaults to X-Project-Id.
    @Value("${project.id.header:X-Project-Id}")
    private String projectIdHeader;

    @Value("${start.upgrade.job:false}")
    private Boolean startUpgradeJob;

    @Value("${filter.n9e.user:[]}")
    private String filterN9eUser;

    @Value("${storm.robot.notify.template.id:}")
    private Long stormRobotNotifyTemplateId;

    @Value("${storm.sms.notify.template.id:}")
    private Long stormSmsNotifyTemplateId;

    @Value("${recover.notify.template.id:}")
    private Long recoverNotifyTemplateId;

    @Value("${recover.sms.notify.template.id:}")
    private Long recoverSmsNotifyTemplateId;

    @Value("${incident.detail.page.url:}")
    private String incidentDetailPageUrl;

    @Value("${aggregation.service.name.json:[]}")
    private String aggregationServiceName;

    @Value("${max.incident.aggregation.query.count:1000}")
    private Integer maxIncidentAggregationQueryCount;

    @Value("${alert.hub.incident.index.name:}")
    private String alertHubIncidentIndexName;

    @Value("${alert.hub.event.index.name:}")
    private String alertHubEventIndexName;

    @Value("${alerthub.es.sync.mode:async}")
    private String esSyncMode;

    @Value("${service.error.terms.values:[]}")
    private String serviceErrorTermsValues;

    @Value("${alert.type.terms.values:[]}")
    private String alertTypeTermsValues;

    @Value("${alert.hub.incident.base.label.key:[]}")
    private String alertHubIncidentBaseLabelKey;

    @Value("${alert.hub.operate.label.key:[]}")
    private String alertHubOperateLabelKey;

    @Value("${label.key.dict.json:[]}")
    private String labelKeyDictJson;

    @Value("${smart.dispatcher.api.rule:}")
    private String apiRule;

    @Value("${smart.dispatcher.service.name.rule:}")
    private String serviceNameRule;

    @Value("${smart.dispatcher.ip.rule:}")
    private String ipRule;

    @Value("${smart.dispatcher.incident.type.rule:}")
    private String incidentTypeRule;

    @Value("${smart.dispatcher.incident.template.rule:}")
    private String incidentTemplateRule;

    @Value("${default.notify.strategy.id:1}")
    private Long defaultNotifyStrategyId;

    @Value("${default.notify.template.id:1}")
    private Long defaultNotifyTemplateId;

    @Value("${default.avatar.host.prefix:}")
    private String defaultAvatarHostPrefix;

    @Value("${url.white.list:}")
    private String urlWhiteList;

    @Value("${apm.index.url:}")
    private String apmIndexUrl;

    @Value("${prometheus.rule:}")
    private String prometheusRule;

    @Value("${query.service.name.rule:}")
    private String queryServiceNameRule;

    @Value("${query.dubbo.metric.service.name.rule:}")
    private String queryDubboMetricServiceNameRule;

    @Value("${query.http.metric.service.name.rule:}")
    private String queryHttpMetricServiceNameRule;

    @Value("${query.ip.rule:}")
    private String queryIpRule;

    @Value("${query.dubbo.url.rule:}")
    private String queryDubboUrlRule;

    @Value("${query.http.url.rule:}")
    private String queryHttpUrlRule;

    @Value("${template.notify.script.template:[]}")
    private String notifyScriptTemplate;

    @Value("${phone.call.notify.template.id:M1653017184}")
    private String phoneCallNotifyTemplateId;

    @Value("${phone.call.interval:10}")
    private Integer phoneCallInterval;

    @Value("${phone.call.recall.times:3}")
    private Integer phoneCallReCallTimes;

    @Value("${phone.call.relation.qywx.notify.template.id:T1714288080}")
    private String phoneCallRelationQyWxNotifyTemplateId;

    @Value("${phone.call.notify.tenant:tcd-alerthub}")
    private String phoneCallNotifyTenant;

    @Value("${phone.call.notify.url:}")
    private String phoneCallNotifyUrl;

    @Value("${phone.call.notify.title:语音告警通知}")
    private String phoneCallNotifyTitle;

    @Value("${notify.content.filter.regex:}")
    private String notifyContentFilterRegex;

    @Value("${template.docs.content:}")
    private String templateDosContent;

    @Value("${mail.notify.limit:100}")
    private Integer mailNotifyLimit;

    @Value("${phone.notify.limit:1000}")
    private Integer phoneNotifyLimit;

    @Value("${sms.notify.limit:1000}")
    private Integer smsNotifyLimit;

    @Value("${wework.application.notify.templateId:T1728628130}")
    private String weWorkApplicationNotifyTemplateId;

    @Value("#{T(io.omnitracing.alerthub.config.ApolloApplicationConfig).csv('${invalid.user.list:}')}")
    private List<String> inValidUserList;

    @Value("${max.notify.retry.times:3}")
    private Integer maxNotifyRetryTimes;

    /**
     * 标签默认值映射
     */
    private Map<String,List<SelectionItemVO>> labelValueDefaultMap;

    @Value("${label.values.default.json:{}}")
    void injectLabelValueDefaultMap(String json) {
        this.labelValueDefaultMap = parseJson("label.values.default.json", json, new TypeReference<Map<String,List<SelectionItemVO>>>() { });
    }

    /**
     * 业务名，groupId映射
     */
    private Map<String, String> groupNameMap;

    @Value("${alert.integration.groupName.map:{}}")
    void injectGroupNameMap(String json) {
        this.groupNameMap = parseJson("alert.integration.groupName.map", json, new TypeReference<Map<String, String>>() { });
    }

    /**
     * 下拉标签key的种类上限
     */
    @Value("${labels.key.max.count:200}")
    private Integer labelsKeyMaxCount;

    /**
     * 下拉标签key允许查询的最早时间点
     */
    @Value("${labels.key.earliest.time:604800}")
    private Integer labelsKeyEarliestTime;

    /**
     * 需要安全拦截的url地址
     */
    // Default = the value every known deployment uses (it is a route, not a secret). The
    // interceptor only acts when security.header.map is non-empty, so this default alone
    // changes nothing. Previously the key had no default and a missing value crashed startup.
    @Value("#{T(io.omnitracing.alerthub.config.ApolloApplicationConfig).csv('${security.urls:/event/push/alert/webhook}')}")
    private List<String> securityUrls;

    /**
     * 告警通知环境
     */
    @Value("${notify.env:}")
    private String notifyEnv;

    /**
     * 通知白名单-仅在测试环境有效
     */
    // Only consulted when notify.env=UAT. Default empty = in UAT nobody is notified until a
    // whitelist is configured (the safe direction for a test environment). The internal
    // value was a list of employee accounts and is intentionally not carried over.
    @Value("#{T(io.omnitracing.alerthub.config.ApolloApplicationConfig).csv('${notify.white.user.list:}')}")
    private List<String> notifyWhiteUserList;

    /**
     * headerName -> 命中规则（正则）
     */
    private Map<String,String> securityHeaderMap;

    @Value("${security.header.map:{}}")
    void injectSecurityHeaderMap(String json) {
        this.securityHeaderMap = parseJson("security.header.map", json, new TypeReference<Map<String,String>>() { });
    }

    /**
     * 打印header内容开关
     */
    @Value("${security.print.header.switch:false}")
    private Boolean printHeaderSwitch;

    @Value("${notify.template.pre.variable.rule:}")
    private String notifyTemplatePreVariableRule;

    @Value("${notify.template.end.variable.rule:}")
    private String notifyTemplateEndVariableRule;

    @Value("${notify.example.template:}")
    private String notifyExampleTemplate;

    @Value("${notify.mock.incident.json:}")
    private String notifyMockIncidentJson;


    /**
     * 可选 HTTP 代理占位配置（已移除 L5/Polaris 寻址）
     */
    @Value("${internet.proxy.modid:0}")
    private Integer modid;

    @Value("${internet.proxy.cmdid:0}")
    private Integer cmdid;


    @Value("${n9e.url.queryDepends:}")
    private String queryDependsUrl;

    /**
     * 查询某个paas节点的上游依赖服务
     */
    @Value("${n9e.url.queryUpDepends:}")
    private String queryUpDependsUrl;

    //所有基于Kafka的告警通知拦截开关收拢
    @Value("${notify.msg.consume.switch:false}")
    private Boolean notifyMsgConsumeSwitch;

    @Value("${phone.called.task.query.url:}")
    private String phoneCalledTaskQueryUrl;

    @Value("${tcop.labels.convert.rule:}")
    private String tcopLabelsConvertRule;

    @Value("${alert.template.inner.variable.json:}")
    private String alertTemplateInnerVariableJson;

    @Value("${alert.template.pre.variable.json:}")
    private String alertTemplatePreVariableJson;

    @Value("${alert.template.colors:}")
    private String alertTemplateColors;

    @Value("${common.template.project.id:0}")
    private Integer commonTemplateProjectId;

    @Value("${alert.template.max.len:4096}")
    private Integer templateMaxLen;

    /**
     * openapi 访问 token，调用方通过 header 传递此 token 进行身份校验
     */
    @Value("${openapi.token:}")
    private String openapiToken;

    @Value("${sync.day.gap:90}")
    private Integer syncDayGap;

    @Value("${sync.hub.event.topic:sync_hub_operate_audit}")
    private String syncHubAuditTopic;

    @Value("${sync.hub.incident.topic:sync_hub_incident}")
    private String syncHubIncidentTopic;

    @Value("${sync.hub.incident.response.topic:sync_hub_incident_response}")
    private String syncHubIncidentResponseTopic;

    @Value("${sync.hub.alert.event.topic:sync_hub_alert_event}")
    private String syncHubAlertEventTopic;

    @Value("${sync.hub.alert.topic:sync_hub_alert}")
    private String syncHubAlertTopic;

    @Value("${sync.alert.his.event.topic:sync_alert_his_event}")
    private String syncAlertHisEventTopic;

    @Value("${sync.max.turn:3}")
    private Integer maxTurn;

    @Value("${ai.guide.template.id:}")
    private Long aiGuideTemplateId;

    @Value("${incident.analysis.topic:incident-diagnosis-topic}")
    private String incidentAnalysisTopic;

    private Map<String,String> robotIdWebhookUrlMap;

    @Value("${robot.id.webhook.url.map:{}}")
    void injectRobotIdWebhookUrlMap(String json) {
        this.robotIdWebhookUrlMap = parseJson("robot.id.webhook.url.map", json, new TypeReference<Map<String,String>>() { });
    }

    /**
     * Splits a comma-separated config value into trimmed, non-empty items.
     *
     * <p>Used instead of SpEL {@code '...'.split(',')} because {@code "".split(",")} yields
     * {@code [""]}, not an empty list — an empty-string entry that silently matches nothing
     * and makes "unset" indistinguishable from "set to one blank item".
     */
    public static List<String> csv(String raw) {
        List<String> out = new java.util.ArrayList<>();
        if (raw == null) {
            return out;
        }
        for (String part : raw.split(",")) {
            String t = part.trim();
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    /**
     * Replaces Apollo's {@code @ApolloJsonValue}: these keys hold JSON objects as strings.
     *
     * <p>Blank or {@code {}} yields an empty, mutable-safe map rather than null, matching the
     * Apollo default of {@code {}}. Malformed JSON fails startup with the offending key in the
     * message: Apollo also refused to bind malformed JSON, and a silently empty map here would
     * turn e.g. a broken webhook map into "notifications quietly go nowhere".
     *
     * <p>Unlike Apollo, values are not hot-reloaded; ConfigMap changes take effect on restart
     * (ADR-0001).
     */
    private static <T> T parseJson(String key, String json, TypeReference<T> type) {
        String v = json == null ? "" : json.trim();
        if (v.isEmpty()) {
            v = "{}";
        }
        try {
            return JsonUtils.toObject(v, type);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Config key '" + key + "' is not valid JSON", e);
        }
    }
}
