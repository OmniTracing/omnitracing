package io.omnitracing.alerthub.common.constants;

import io.omnitracing.alerthub.util.UserUtil;

/**
 * @create 2024/1/21 21:22
 * @description 告警分配使用常量
 */
public class AlertDispatcherConstants {

    public static final String ALERT_LEVEL_PROP = "alertLevel";

    public static final String RECEIVER_PROP = "receiver";

    //命中策略信息，方便观测
    public static final String MATCH_STRATEGY = "match_strategy";

    public static final String IS_SMART_DISPATCH = "is_smart_dispatch";

    public static final String STORM_THRESHOLD = "storm_threshold";

    public static final String INCIDENT_DETAIL_PAGE_URL = "incident_detail_page_url";

    public static final String NOTIFY_CHANNEL = "notify_channel";
    //通知来源类型
    public static final String NOTIFY_TYPE = "notify_type";

    public static final Integer ALERT_BEGIN_LEVEL = 1;

    public static final String ALERT_BEGIN_LEVEL_STR = "1";

    public static final Integer SUCCESS_WEWORK_ROBOT_CODE = 0;

    public static final String SUCCESS_WEWORK_ROBOT_MSG = "ok";

    public static final String CONTENT_PROP = "content";

    public static final String MARKDOWN_PROP = "markdown";

    public static final String ATTACHMENTS_PROP = "attachments";

    public static final String RECEIVER_FORMAT_STR = "<@%s>";

    public static final String INCIDENT_ID_REPLACE = "#incidentId";

    public static final String INCIDENT_ID_KEY = "incidentId";

    public static final String SNOOZE_MINUTE = "snoozeMinute";



    public static final String DUBBO_API = "dubbo";

    public static final String HTTP_API = "http";

    public static final String SYSTEM_CLOSE = UserUtil.SYSTEM;

    public static final Integer ALL_GROUP_USER = 0;

    public static final String SUCCESS = "success";

    public static final String DEFAULT_NULL_DESC = "无";

    public static final String SERVICE_NAME_PROMQL = "\\$service_name";

    public static final String ALL_SERVICE_NAME = "全部服务";

    public static final Integer REDIS_LIST_BATCH_VISIT_SIZE = 200;

    //短信发送的业务类型
    public static final Integer SMS_BIZ_TYPE = 2;

    public static final Integer MOPS_PHONE_CALL_SUCCESS_CODE = 0;

    public static final String PHONE_CALL_MSG_FIELD = "msg";

}
