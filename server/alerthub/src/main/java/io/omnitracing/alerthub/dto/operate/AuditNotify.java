package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import io.omnitracing.alerthub.common.bo.req.AlertNotifyReqBO;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 通知
 * 标题：以{{.by}}通知到xx，yy群 （如果失败，给出提示）
 *
 * @create 2024/1/11 17:26
 */

@Data
public class AuditNotify extends OperateAuditEvent {

    /**
     * 分派环节,通知环节索引，从0开始
     */
    @JsonProperty("layerIdx")
    private int layerIdx;

    /**
     * 接收人合集
     */
    @JsonProperty("persons")
    private List<AuditNotifyPersonsItem> persons;

    /**
     * 通知渠道
     * "email": "邮件", "voice": "语音", "sms": "短信", "feishu": "飞书机器人", "dingtalk": "钉钉机器人",
     * "wecom": "企微机器人", "feishu_app": "飞书应用", "dingtalk_app": "钉钉应用", "wecom_app": "企微应用"
     */
    @JsonProperty("by")
    private String by;

    /**
     * 通知渠道的枚举code
     */
    @JsonProperty("byCode")
    private Integer byCode;

    @JsonProperty("msgId")
    private String msgId;

    /**
     * 批次号id
     */
    @JsonProperty("batchId")
    private Long batchId;

    /**
     * 单聊对象列表
     * by为sms/email/vioce时一定存在，by为feishu_app/wecom_app/dingtalk_app时可能存在
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuditNotifyPersonsItem {

        /**
         * 人员ID
         */
        @JsonProperty("personId")
        private String personId;

        /**
         * 失败原因，如“用户未接听（正在通话)”、“未绑定邮箱”等
         */
        @JsonProperty("failedReason")
        private String failedReason;
    }

    public static AuditNotify toAuditNotify(AlertNotifyReqBO alertNotifyReqBO, AlertChannelEnum channelEnum) {
        AuditNotify auditNotify = new AuditNotify();
        auditNotify.setBy(channelEnum.getDesc());
        auditNotify.setByCode(channelEnum.getCode());
        ArrayList<AuditNotifyPersonsItem> persons = new ArrayList<>();
        for (String receiver : alertNotifyReqBO.getReceivers()) {
            persons.add(new AuditNotify.AuditNotifyPersonsItem(receiver, ""));
        }
        auditNotify.setBatchId(alertNotifyReqBO.getBatchId());
        auditNotify.setPersons(persons);
        auditNotify.setAuditBaseInfo(new AuditBaseInfo()
                .setRefId(alertNotifyReqBO.getIncidentId())
                .setType(OperateAuditTypeEnum.I_NOTIFY)
        );
        return auditNotify;
    }
}
