package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

import java.util.List;

/**
 * 标题：将处理人员从{{.from}}转派为{{.to}}     From和To为PersonID，需要替换为名称，如果from本身为0，则为：指派{{.to}}为处理人员
 */
@Data
public class AuditSystemNotify extends OperateAuditEvent {

    /**
     * 通知类型，
     * 枚举值："f": "fire，触发通知", "r": "refire，循环通知", "u": "upgrade，升级通知"
     */
    @JsonProperty("fire_type")
    private String fireType;

    /**
     * 通知环节索引，从0开始
     */
    @JsonProperty("layer_idx")
    private int layerIdx;

    /**
     * 通知对象
     */
    @JsonProperty("targets")
    private List<Target> targets;


    /**
     * 其他渠道
     * 枚举： "dingtalk": "钉钉", "wecom": "微信",   "feishu": "飞书"
     */
    @JsonProperty("webhooks")
    private List<Target> webhooks;

    /**
     * 策略ID
     */
    @JsonProperty("rule_id")
    private String ruleId;

    /**
     * 策略名称
     */
    @JsonProperty("rule_name")
    private String ruleName;

    /**
     * 通知对象
     */
    @Data
    public static class Target {

        /**
         * 人员ID
         */
        @JsonProperty("person_id")
        private String to;

        /**
         * 通知渠道，email、sms、voice
         * "email": "邮件",  "voice": "语音", "sms": "短信"
         */
        @JsonProperty("by")
        private String by;
    }

}
