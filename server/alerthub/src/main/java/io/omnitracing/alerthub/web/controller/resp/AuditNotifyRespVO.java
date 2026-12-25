package io.omnitracing.alerthub.web.controller.resp;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @date 2025/12/26
 * @description
 */
@Data
public class AuditNotifyRespVO {

    /**
     * 分派环节,通知环节索引，从0开始
     */
    @JsonProperty("layerIdx")
    private int layerIdx;

    /**
     * 接收人合集
     */
    @JsonProperty("persons")
    private List<AuditNotifyPersonsItemVO> persons;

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
    public static class AuditNotifyPersonsItemVO {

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

        /**
         * 通知结果详情记录
         */
        private List<NotifyDetailRespVO> notifyDetailList;

        /**
         * 通知状态文案
         */
        private String notifyStatusMsg;

        /**
         * 通知状态code
         */
        private Integer notifyStatusCode;
    }

    @Data
    public static class NotifyDetailRespVO {

        /**
         * 通知时间
         */
        private String requestTime;

        /**
         * 通知记录
         */
        private String requestMsg;

    }

}
