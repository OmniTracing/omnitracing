package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * alert_his_event表对应的PO，该表由n9e项目维护
 * 注意：该表使用first_trigger_time（秒级时间戳）作为时间字段，而非create_at
 */
@Data
@Accessors(chain = true)
@TableName("alert_his_event")
public class AlertHisEventPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String cate;
    private Long datasourceId;
    private String cluster;
    private Long groupId;
    private String groupName;
    private String hash;
    private Long ruleId;
    private String ruleName;
    private String ruleNote;
    private String ruleProd;
    private String ruleAlgo;
    private Integer severity;
    private Integer promForDuration;
    private String promQl;
    private Integer promEvalInterval;
    private String callbacks;
    private String runbookUrl;
    private Integer notifyRecovered;
    private String notifyChannels;
    private String notifyGroups;
    private Integer notifyCurNumber;
    private Integer isRecovered;
    private Long recoverTime;
    private Long lastEvalTime;
    private Integer enableDispatchStrategy;
    private String notifyUsers;
    private String targetIdent;
    private String targetNote;
    private Long firstTriggerTime;
    private Long triggerTime;
    private String triggerValue;
    private String annotations;
    private String ruleConfig;
    private String tags;
}
