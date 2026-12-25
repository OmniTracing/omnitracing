//package io.omnitracing.alerthub.repository.domain;
//
//import java.io.IOException;
//
///**
// * @create 2023/12/27 15:58
// */
//
//@lombok.Data
//public class ApifoxModel {
//    /**
//     * 数据对象
//     */
//    private Incident data;
//    /**
//     * 错误信息
//     */
//    private Error error;
//}
//
//// Incident.java
//
//package com.apifox;
//
//        import java.util.List;
//        import java.util.Map;
//
///**
// * 数据对象
// *
// * Incident
// */
//@lombok.Data
//public class Incident {
//    /**
//     * 首次认领时间戳，单位秒，如果有多个人认领告警，该字段为首次认领时间。如果取消认领，该值重置为0
//     */
//    private Long ackTime;
//    /**
//     * 关联告警数量
//     */
//    private Long alertCnt;
//    /**
//     * 指派信息，上一轮手动或自动指派的信息，升级或重新指派时会发更新该值
//     */
//    private Assignment assignedTo;
//    /**
//     * 协作空间ID，为0代表全局故障
//     */
//    private Long channelid;
//    /**
//     * 协作空间名称
//     */
//    private String channelName;
//    /**
//     * 手动关闭时间戳，单位秒，故障自动恢复时，故障也将自动关闭
//     */
//    private Long closeTime;
//    /**
//     * 关闭人ID
//     */
//    private Long closerid;
//    /**
//     * 发起人ID
//     */
//    private long creatorid;
//    /**
//     * 集成来源，故障聚合的第一条告警的集成来源
//     */
//    private Long dataSourceid;
//    /**
//     * 集成类型，故障聚合的第一条告警的集成类型
//     */
//    private String dataSourceType;
//    /**
//     * 故障去重key，故障聚合的第一条告警的alert_key
//     */
//    private String dedupKey;
//    /**
//     * 描述
//     */
//    private String description;
//    /**
//     * 结束时间戳，单位秒，当故障自动恢复时，此值不为0；手动关闭故障时，该值可能为0
//     */
//    private long endTime;
//    /**
//     * 聚合方式
//     */
//    private GroupMethod groupMethod;
//    /**
//     * 影响
//     */
//    private String impact;
//    /**
//     * 故障ID
//     */
//    private String incidentid;
//    /**
//     * 严重程度，枚举值：Info，Warning，Critical
//     */
//    private IncidentSeverity incidentSeverity;
//    /**
//     * 故障状态，枚举值：Info，Warning，Critical，Ok
//     */
//    private IncidentStatus incidentStatus;
//    private Map<String, Object> labels;
//    /**
//     * 最后一条告警的开始时间戳，单位秒
//     */
//    private long lastTime;
//    /**
//     * 短标识，可能重复
//     */
//    private String num;
//    /**
//     * 处理进度，枚举值：Triggered, In Progress, Closed
//     */
//    private Progress progress;
//    /**
//     * 解决办法
//     */
//    private String resolution;
//    /**
//     * 处理人ID列表，该值跟assigned_to无绝对关系，该值可能因人员直接认领或关闭故障而更新
//     */
//    private List<Responder> responders;
//    /**
//     * 故障原因
//     */
//    private String rootCause;
//    /**
//     * 屏蔽时间戳，单位秒，取消关闭或认领时，该值重置为0
//     */
//    private long snoozedBefore;
//    /**
//     * 开始时间戳，单位秒，单位秒
//     */
//    private long startTime;
//    /**
//     * 标题
//     */
//    private String title;
//}
//
//// Assignment.java
//
//package com.apifox;
//
//        import java.util.List;
//
///**
// * 指派信息，上一轮手动或自动指派的信息，升级或重新指派时会发更新该值
// *
// * Assignment
// */
//@lombok.Data
//public class Assignment {
//    /**
//     * 分派策略ID，与分派人员二选一
//     */
//    private String escalateRuleid;
//    /**
//     * 分派策略名称
//     */
//    private String escalateRuleName;
//    /**
//     * 分派层级，当分派到一个策略时，可以指定分派的层级
//     */
//    private Long layerIdx;
//    /**
//     * 层级人员替换，当分派到一个策略时，可以同时设置不同层级的人员
//     */
//    private LayerPersonReset layerPersonReset;
//    /**
//     * 直接分派人员列表，与分派策略二选一
//     */
//    private List<String> personids;
//    /**
//     * 指派类型
//     */
//    private Type type;
//}
//
//// LayerPersonReset.java
//
//package com.apifox;
//
///**
// * 层级人员替换，当分派到一个策略时，可以同时设置不同层级的人员
// */
//@lombok.Data
//public class LayerPersonReset {
//    /**
//     * 层级ID到人员替换
//     */
//    private PersonGroup the0;
//}
//
//// PersonGroup.java
//
//package com.apifox;
//
//        import java.util.List;
//
///**
// * 层级ID到人员替换
// *
// * PersonGroup
// */
//@lombok.Data
//public class PersonGroup {
//    /**
//     * 个人ID列表，team_ids,person_ids和schedule_to_role_ids三者至少有一个
//     */
//    private List<Long> personids;
//    /**
//     * 排班ID与角色ID列表，team_ids,person_ids和schedule_to_role_ids三者至少有一个
//     */
//    private ScheduleToRoleids scheduleToRoleids;
//    /**
//     * 团队ID列表，team_ids,person_ids和schedule_to_role_ids三者至少有一个
//     */
//    private List<Long> teamids;
//}
//
//// ScheduleToRoleids.java
//
//package com.apifox;
//
//        import java.util.List;
//
///**
// * 排班ID与角色ID列表，team_ids,person_ids和schedule_to_role_ids三者至少有一个
// */
//@lombok.Data
//public class ScheduleToRoleids {
//    private List<Long> scheduleid;
//}
//
//// Type.java
//
//package com.apifox;
//
//        import java.io.IOException;
//
///**
// * 指派类型
// */
//public enum Type {
//    ASSIGN, ESCALATE, REASSIGN, REOPEN;
//
//    public String toValue() {
//        switch (this) {
//            case ASSIGN: return "assign";
//            case ESCALATE: return "escalate";
//            case REASSIGN: return "reassign";
//            case REOPEN: return "reopen";
//        }
//        return null;
//    }
//
//    public static Type forValue(String value) throws IOException {
//        if (value.equals("assign")) return ASSIGN;
//        if (value.equals("escalate")) return ESCALATE;
//        if (value.equals("reassign")) return REASSIGN;
//        if (value.equals("reopen")) return REOPEN;
//        throw new IOException("Cannot deserialize Type");
//    }
//}
//
//// GroupMethod.java
//
//package com.apifox;
//
//        import java.io.IOException;
//
///**
// * 聚合方式
// */
//public enum GroupMethod {
//    I, N, P;
//
//    public String toValue() {
//        switch (this) {
//            case I: return "i";
//            case N: return "n";
//            case P: return "p";
//        }
//        return null;
//    }
//
//    public static GroupMethod forValue(String value) throws IOException {
//        if (value.equals("i")) return I;
//        if (value.equals("n")) return N;
//        if (value.equals("p")) return P;
//        throw new IOException("Cannot deserialize GroupMethod");
//    }
//}
//
//// IncidentSeverity.java
//
//package com.apifox;
//
//        import java.io.IOException;
//
///**
// * 严重程度，枚举值：Info，Warning，Critical
// */
//public enum IncidentSeverity {
//    CRITICAL, INFO, WARNING;
//
//    public String toValue() {
//        switch (this) {
//            case CRITICAL: return "Critical";
//            case INFO: return "Info";
//            case WARNING: return "Warning";
//        }
//        return null;
//    }
//
//    public static IncidentSeverity forValue(String value) throws IOException {
//        if (value.equals("Critical")) return CRITICAL;
//        if (value.equals("Info")) return INFO;
//        if (value.equals("Warning")) return WARNING;
//        throw new IOException("Cannot deserialize IncidentSeverity");
//    }
//}
//
//// IncidentStatus.java
//
//package com.apifox;
//
//        import java.io.IOException;
//
///**
// * 故障状态，枚举值：Info，Warning，Critical，Ok
// */
//public enum IncidentStatus {
//    CRITICAL, INFO, OK, WARNING;
//
//    public String toValue() {
//        switch (this) {
//            case CRITICAL: return "Critical";
//            case INFO: return "Info";
//            case OK: return "Ok";
//            case WARNING: return "Warning";
//        }
//        return null;
//    }
//
//    public static IncidentStatus forValue(String value) throws IOException {
//        if (value.equals("Critical")) return CRITICAL;
//        if (value.equals("Info")) return INFO;
//        if (value.equals("Ok")) return OK;
//        if (value.equals("Warning")) return WARNING;
//        throw new IOException("Cannot deserialize IncidentStatus");
//    }
//}
//
//// Progress.java
//
//package com.apifox;
//
//        import java.io.IOException;
//
///**
// * 处理进度，枚举值：Triggered, In Progress, Closed
// */
//public enum Progress {
//    CLOSED, PROCESSING, TRIGGERED;
//
//    public String toValue() {
//        switch (this) {
//            case CLOSED: return "Closed";
//            case PROCESSING: return "Processing";
//            case TRIGGERED: return "Triggered";
//        }
//        return null;
//    }
//
//    public static Progress forValue(String value) throws IOException {
//        if (value.equals("Closed")) return CLOSED;
//        if (value.equals("Processing")) return PROCESSING;
//        if (value.equals("Triggered")) return TRIGGERED;
//        throw new IOException("Cannot deserialize Progress");
//    }
//}
//
//// Responder.java
//
//package com.apifox;
//
///**
// * Responder
// */
//@lombok.Data
//public class Responder {
//    /**
//     * 认领时间，为0代表此人未认领
//     */
//    private long acknowledgedAt;
//    /**
//     * 指派时间
//     */
//    private long assignedAt;
//    /**
//     * 人员ID
//     */
//    private long personid;
//}
//
//// Error.java
//
//package com.apifox;
//
///**
// * 错误信息
// *
// * Error
// */
//@lombok.Data
//public class Error {
//    /**
//     * 错误码
//     */
//    private Code code;
//    /**
//     * 错误描述
//     */
//    private String message;
//}
//
//// Code.java
//
//package com.apifox;
//
//        import java.io.IOException;
//
///**
// * 错误码
// */
//public enum Code {
//    ACCESS_DENIED, BAD_REQUEST, BALANCE_NOT_ENOUGH, DANGEROUS_OPERATION, INTERNAL_ERROR, INVALID_CONTENT_TYPE, INVALID_PARAMETER, METHOD_NOT_ALLOWED, REQUEST_LOCKED, REQUEST_TOO_FREQUENTLY, REQUEST_VERIFY_REQUIRED, RESOURCE_NOT_FOUND, ROUTE_NOT_FOUND, UNAUTHORIZED, UNDONED_ORDER_EXIST;
//
//    public String toValue() {
//        switch (this) {
//            case ACCESS_DENIED: return "AccessDenied";
//            case BAD_REQUEST: return "BadRequest";
//            case BALANCE_NOT_ENOUGH: return "BalanceNotEnough";
//            case DANGEROUS_OPERATION: return "DangerousOperation";
//            case INTERNAL_ERROR: return "InternalError";
//            case INVALID_CONTENT_TYPE: return "InvalidContentType";
//            case INVALID_PARAMETER: return "InvalidParameter";
//            case METHOD_NOT_ALLOWED: return "MethodNotAllowed";
//            case REQUEST_LOCKED: return "RequestLocked";
//            case REQUEST_TOO_FREQUENTLY: return "RequestTooFrequently";
//            case REQUEST_VERIFY_REQUIRED: return "RequestVerifyRequired";
//            case RESOURCE_NOT_FOUND: return "ResourceNotFound";
//            case ROUTE_NOT_FOUND: return "RouteNotFound";
//            case UNAUTHORIZED: return "Unauthorized";
//            case UNDONED_ORDER_EXIST: return "UndonedOrderExist";
//        }
//        return null;
//    }
//
//    public static Code forValue(String value) throws IOException {
//        if (value.equals("AccessDenied")) return ACCESS_DENIED;
//        if (value.equals("BadRequest")) return BAD_REQUEST;
//        if (value.equals("BalanceNotEnough")) return BALANCE_NOT_ENOUGH;
//        if (value.equals("DangerousOperation")) return DANGEROUS_OPERATION;
//        if (value.equals("InternalError")) return INTERNAL_ERROR;
//        if (value.equals("InvalidContentType")) return INVALID_CONTENT_TYPE;
//        if (value.equals("InvalidParameter")) return INVALID_PARAMETER;
//        if (value.equals("MethodNotAllowed")) return METHOD_NOT_ALLOWED;
//        if (value.equals("RequestLocked")) return REQUEST_LOCKED;
//        if (value.equals("RequestTooFrequently")) return REQUEST_TOO_FREQUENTLY;
//        if (value.equals("RequestVerifyRequired")) return REQUEST_VERIFY_REQUIRED;
//        if (value.equals("ResourceNotFound")) return RESOURCE_NOT_FOUND;
//        if (value.equals("RouteNotFound")) return ROUTE_NOT_FOUND;
//        if (value.equals("Unauthorized")) return UNAUTHORIZED;
//        if (value.equals("UndonedOrderExist")) return UNDONED_ORDER_EXIST;
//        throw new IOException("Cannot deserialize Code");
//    }
//}
