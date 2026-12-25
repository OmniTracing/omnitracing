//package io.omnitracing.alerthub.util;
//
//
//import io.omnitracing.alerthub.OperateAuditTypeEnum;
//import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
//import io.omnitracing.alerthub.dto.operate.AuditAssign;
//import io.omnitracing.alerthub.dto.operate.AuditFlapping;
//import io.omnitracing.alerthub.dto.operate.AuditIncident;
//import io.omnitracing.alerthub.dto.operate.AuditInhibit;
//import io.omnitracing.alerthub.dto.operate.AuditNew;
//import io.omnitracing.alerthub.dto.operate.AuditNotify;
//import io.omnitracing.alerthub.dto.operate.AuditSilence;
//
//import java.util.Date;
//import java.util.HashMap;
//
///**
// * 审计日志解析工具类
// * @create 2024/1/11 16:47
// */
//public class OperateAuditUtils {
//
//    public static String get(OperateAuditTypeEnum typeEnum, Object object) {
//        // 合并新故障
//        if (OperateAuditTypeEnum.I_MERGE == typeEnum) {
//            return getMerge((AuditIncident) object);
//        }
//        // 评论
//        if (OperateAuditTypeEnum.I_COMM == typeEnum) {
//            return getComment((String) object);
//        }
//        // 通知
//        if (OperateAuditTypeEnum.I_NOTIFY == typeEnum) {
//            return getNotify((AuditNotify) object);
//        }
//        // 分派
//        if (OperateAuditTypeEnum.I_ASSIGN == typeEnum) {
//            return getAssign((AuditAssign) object);
//        }
//        // 手动创建新故障
//        if (OperateAuditTypeEnum.I_NEW == typeEnum) {
//            return getAuditNew((AuditNew) object);
//        }
//        // 手动创建新故障
//        if (OperateAuditTypeEnum.I_REOPEN == typeEnum) {
//            return reopen((String) object);
//        }
//        // 认领了该故障
//        if (OperateAuditTypeEnum.I_ACK == typeEnum) {
//            return ack((Long) object);
//        }
//        // 取消屏蔽该故障
//        if (OperateAuditTypeEnum.I_WAKE == typeEnum) {
//            return wake((Long) object);
////            return null;
//        }
//        // 屏蔽了该故障
//        if (OperateAuditTypeEnum.I_SNOOZE == typeEnum) {
//            return snooze((Long) object);
//        }
//        // 抑制了该故障
//        if (OperateAuditTypeEnum.I_M_INHIBIT == typeEnum) {
//            return inhibit((AuditInhibit) object);
//        }
//        // 触发风暴预警
//        if (OperateAuditTypeEnum.I_STORM == typeEnum) {
//            return storm((Long) object);
//        }
//        // 收敛了该故障
//        if (OperateAuditTypeEnum.I_M_FLAPPING == typeEnum) {
//            return flapping((AuditFlapping) object);
//        }
//
//        // 收敛了该故障
//        if (OperateAuditTypeEnum.I_M_SILENCE == typeEnum) {
//            return silence((AuditSilence) object);
//        }
//
//        // 收敛了该故障
//        if (OperateAuditTypeEnum.I_RSLV == typeEnum) {
//            return rslv((String) object);
//        }
//        return null;
//    }
//
//    /**
//     * 静默了该故障
//     * 标题：故障被静默，没有触发通知。详情：静默规则：{{.rule_name}}
//     * @param auditSilence
//     * @return
//     */
//    private static String silence(AuditSilence auditSilence) {
//        return JsonUtils.toString(auditSilence);
//    }
//
//    /**
//     * 抑制了该故障
//     * 标题：故障状态变化频繁，将收敛通知{{.Flapping.MuteMinutes}}分钟，建议您优化告警策略。 收敛配置：{{.in_mins}}分钟内在，状态变化超过{{.max_changes}}次，屏蔽{{.mute_mins}}分钟
//     * @param flapping
//     * @return
//     */
//    private static String flapping(AuditFlapping flapping) {
//        return JsonUtils.toString(flapping);
//    }
//
//    /**
//     * 触发风暴预警
//     * 标题：聚合告警达到{{.threshold}}条，触发风暴预警
//     * @param threshold 聚合告警条数
//     * @return
//     */
//    private static String storm(Long threshold) {
//        HashMap<String, Long> map = new HashMap<>();
//        map.put("threshold", threshold);
//        return JsonUtils.toString(map);
//    }
//
//    /**
//     * 抑制了该故障
//     * 标题：故障被抑制，没有触发通知。详情：抑制规则{{.RuleID}}，源故障{{.SourceAlertID}}
//     * @param inhibit
//     * @return
//     */
//    private static String inhibit(AuditInhibit inhibit) {
//        return JsonUtils.toString(inhibit);
//    }
//
//    /**
//     * 屏蔽了该故障
//     * 标题：屏蔽故障2小时/20分钟，期间不触发通知和升级
//     * @param minutes 屏蔽分钟数
//     * @return
//     */
//    private static String snooze(Long minutes) {
//        HashMap<String, Long> map = new HashMap<>();
//        map.put("minutes", minutes);
//        return JsonUtils.toString(map);
//    }
//
//    /**
//     * 取消屏蔽该故障
//     * 标题：取消屏蔽故障
//     * @param snoozedBefore 屏蔽到那个时间点 的时间戳
//     * @return
//     */
//    private static String wake(Long snoozedBefore) {
////        HashMap<String, Long> map = new HashMap<>();
////        map.put("snoozedBefore", snoozedBefore);
////        return JsonUtils.toString(map);
//        return null;
//    }
//
//    /**
//     * 取消屏蔽该故障
//     * 标题：认领了故障
//     * @return
//     */
//    private static String ack(Long handleStatus) {
//        HashMap<String, Long> map = new HashMap<>();
//        map.put("handleStatus", handleStatus);
//        return JsonUtils.toString(map);
//    }
//
//    /**
//     * 手动解决并关闭该故障
//     * "标题：手动 | 关联告警自动恢复，系统自动关闭故障"
//     * @param from 动作来源,  "enum": ["event", "autorslv", "console", "card", "wcard"]
//     * @return
//     */
//    private static String rslv(String from) {
//        HashMap<String, String> map = new HashMap<>();
//        map.put("from", from);
//        return JsonUtils.toString(map);
//    }
//
//    /**
//     * 重新打开故障
//     * 标题：重新打开故障，详情：
//     * @param reason
//     * @return
//     */
//    private static String reopen(String reason) {
//        HashMap<String, String> map = new HashMap<>();
//        map.put("reason", reason);
//        return JsonUtils.toString(map);
//    }
//
//    /**
//     * 分派
//     * @param auditNew
//     * 标题：触发新故障 | 手动创建新故障 详情：严重程度，故障标题
//     * @return
//     */
//    private static String getAuditNew(AuditNew auditNew) {
//        return JsonUtils.toString(auditNew);
//    }
//
//    /**
//     * 重新分派了处理人员
//     * 标题：将故障指派(assign)/升级(escalate)/重新指派(reassign/reopen)给{{.to}} ，分派策略：xx，环节yy
//     * @param auditAssign
//     * @return
//     */
//    private static String getAssign(AuditAssign auditAssign) {
//        return JsonUtils.toString(auditAssign);
//    }
//
//    /**
//     * 发表评论
//     * 标题：发起了评论   详情：{{.comment}}
//     * @param comment
//     * @return
//     */
//    private static String getComment(String comment) {
//        HashMap<String, String> map = new HashMap<>();
//        map.put("comment", comment);
//        return JsonUtils.toString(map);
//    }
//
//    /**
//     * 合并故障
//     * source标题：手动合并故障至{{.target_incident.title}}  title可跳转   target标题：手动将{{.source_incidents.titles}}等故障合并至当前故障     详情：{{.comment}}"
//     * @param auditIncident
//     * @return
//     */
//    private static String getMerge(AuditIncident auditIncident) {
//        return JsonUtils.toString(auditIncident);
//    }
//
//    /**
//     * 通知
//     * 标题：以{{.by}}通知到xx，yy群 （如果失败，给出提示）
//     * @param auditNotify
//     * @return
//     */
//    private static String getNotify(AuditNotify auditNotify) {
//        return JsonUtils.toString(auditNotify);
//    }
//
//    private static HubOperateAuditPO get(String accountId){
//        HubOperateAuditPO hubOperateAuditPO = new HubOperateAuditPO()
//                .setAccountId(accountId)
//                .setUpdateAt(new Date())
//                .setCreateAt(new Date());
//        return hubOperateAuditPO;
//    }
//
//}
