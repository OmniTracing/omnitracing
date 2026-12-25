package io.omnitracing.alerthub;

import io.omnitracing.alerthub.dto.operate.AuditAck;
import io.omnitracing.alerthub.dto.operate.AuditAssign;
import io.omnitracing.alerthub.dto.operate.AuditFlapping;
import io.omnitracing.alerthub.dto.operate.AuditInhibit;
import io.omnitracing.alerthub.dto.operate.AuditNew;
import io.omnitracing.alerthub.dto.operate.AuditNotify;
import io.omnitracing.alerthub.dto.operate.AuditRslv;
import io.omnitracing.alerthub.dto.operate.AuditSilence;
import io.omnitracing.alerthub.dto.operate.AuditSnooze;
import io.omnitracing.alerthub.dto.operate.AuditStorm;
import io.omnitracing.alerthub.dto.operate.AuditSystemNew;
import io.omnitracing.alerthub.dto.operate.AuditWake;

import java.util.Arrays;

/**
 * a开头为系统触发的操作日志
 * i开头为手动触发的操作日志
 * 审计日志类型
 * @create 2023/12/22 14:23
 */
public enum OperateAuditTypeEnum {

    /**
     * 告警.触发
     */
    A_NEW("a_new", "告警.触发", AuditSystemNew.class),

//    /**
//     * 告警.更新
//     */
//    A_UPDATE("a_update", "告警.更新", AuditSystemUpdate.class),

//    /**
//     * 告警.评论
//     */
//    A_COMM("a_comm", "告警.评论", AuditSystemComment.class),

//    /**
//     * 告警.开始处理
//     */
//    A_ACK("a_ack", "告警.开始处理", OperateAuditEvent.class),

//    /**
//     * 告警.取消处理
//     */
//    A_UNACK("a_unack", "告警.取消处理", OperateAuditEvent.class),

//    /**
//     * 告警.关闭
//     */
//    A_CLOSE("a_close", "告警.关闭", OperateAuditEvent.class),

//    /**
//     * 告警.合并至故障
//     */
//    A_MERGE("a_merge", "告警.合并至故障", AuditSystemMerge.class),

//    /**
//     * 告警.指派或转派
//     */
//    A_TRANS("a_trans", "告警.指派或转派", AuditSystemTrans.class),

//    /**
//     * 告警.屏蔽
//     */
//    A_SNOOZE("a_snooze", "告警.屏蔽", AuditSnooze.class),

//    /**
//     * 告警.取消屏蔽
//     */
//    A_WAKE("a_wake", "告警.取消屏蔽", AuditWake.class),

    /**
//     * 告警.通知
//     */
//    A_NOTIFY("a_notify", "告警.通知", AuditSystemNotify.class),

    /**
     * 手动创建新的故障
     */
    I_NEW("i_new", "手动创建新的故障", AuditNew.class),

//    /**
//     * 发起评论
//     */
//    I_COMM("i_comm", "发起评论", AuditComment.class),

//    /**
//     * 手动合并故障
//     */
//    I_MERGE("i_merge", "手动合并故障", AuditIncident.class),

    /**
     * 触发系统通知
     */
    I_NOTIFY("i_notify", "触发系统通知", AuditNotify.class),

    /**
     * 重新分派了处理人员
     */
    I_ASSIGN("i_assign", "重新分派了处理人员", AuditAssign.class),

    /**
     * 触发风暴预警
     */
    I_STORM("i_storm", "触发风暴预警", AuditStorm.class),

    /**
     * 静默了该故障
     */
    I_M_SILENCE("i_m_silence", "静默了该故障", AuditSilence.class),

    /**
     * 抑制了该故障
     */
    I_M_INHIBIT("i_m_inhibit", "抑制了该故障", AuditInhibit.class),

    /**
     * 收敛了该故障
     */
    I_M_FLAPPING("i_m_flapping", "收敛了该故障", AuditFlapping.class),

    /**
     * 屏蔽了该故障
     */
    I_SNOOZE("i_snooze", "屏蔽了该故障", AuditSnooze.class),

//    /**
//     * 新增了处理人员
//     */
//    I_A_RSPD("i_a_rspd", "新增了处理人员", AuditRspd.class),

    /**
     * 认领了该故障
     */
    I_ACK("i_ack", "认领了该故障", AuditAck.class),

//    /**
//     * 取消认领该故障
//     */
//    I_UNACK("i_unack", "取消认领该故障", OperateAuditEvent.class),

    /**
     * 取消屏蔽该故障
     */
    I_WAKE("i_wake", "取消屏蔽该故障", AuditWake.class),

//    /**
//     * 分派或转派新的负责人员
//     */
//    I_TRANS("i_trans", "分派或转派新的负责人员", AuditTrans.class),

    /**
     * 手动解决并关闭该故障
     */
    I_RSLV("i_rslv", "手动解决并关闭该故障", AuditRslv.class),

//    /**
//     * 重新打开该故障
//     */
//    I_REOPEN("i_reopen", "重新打开该故障", AuditReopen.class),

//    /*
//     * 更新了处理人员为
//     */
//    I_R_RESP("i_r_resp", "更新了处理人员为", OperateAuditEvent.class),

//    /**
//     * 更新了标题
//     */
//    I_R_TITLE("i_r_title", "更新了标题", AuditRtitle.class),

//    /**
//     * 更新自定义字段
//     */
//    I_R_FIELD("i_r_field", "更新自定义字段", AuditRfield.class),

//    /**
//     * 更新了故障描述
//     */
//    I_R_DESC("i_r_desc", "更新了故障描述", OperateAuditEvent.class),

//    /**
//     * 更新了故障影响
//     */
//    I_R_IMPACT("i_r_impact", "更新了故障影响", OperateAuditEvent.class),

//    /**
//     * 更新了故障根本原因
//     */
//    I_R_RC("i_r_rc", "更新了故障根本原因", OperateAuditEvent.class),

//    /**
//     * 更新了故障解决方案
//     */
//    I_R_RSLTN("i_r_rsltn", "更新了故障解决方案", OperateAuditEvent.class),

//    /**
//     * 更新了故障严重程度
//     */
//    I_R_SEVERITY("i_r_severity", "更新了故障严重程度", AuditRseverity.class),

//    /**
//     * 成功触发了自定义操作
//     */
//    I_CUSTOM("i_custom", "成功触发了自定义操作", AuditCustom.class),

    ;

    private String code;
    private String name;
    private Class className;

    OperateAuditTypeEnum(String code, String name, Class className) {
        this.code = code;
        this.name = name;
        this.className = className;
    }

    public static OperateAuditTypeEnum getByCode(String code){
        return Arrays.stream(OperateAuditTypeEnum.values()).filter(t -> t.code.equals(code)).findAny().orElse(null);
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public Class getClassName() {
        return className;
    }


}
