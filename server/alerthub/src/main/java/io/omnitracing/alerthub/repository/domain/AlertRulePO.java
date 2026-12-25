package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * alert_rule表对应的PO
 * 注意：该表使用bigint类型的秒级时间戳（create_at/update_at）作为时间字段
 */
@Data
@Accessors(chain = true)
@TableName("alert_rule")
public class AlertRulePO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 告警规则类型（如prometheus、host等）
     */
    private String cate;

    /**
     * 数据源ID列表
     */
    private String datasourceIds;

    /**
     * 集群
     */
    private String cluster;

    /**
     * 规则名称
     */
    private String name;

    /**
     * 规则备注
     */
    private String note;

    /**
     * 规则产品类型（metric、log等）
     */
    private String prod;

    /**
     * 算法（如阈值、同比、环比等）
     */
    private String algorithm;

    /**
     * 算法参数
     */
    private String algoParams;

    /**
     * 延迟执行时长
     */
    private Integer delay;

    /**
     * 告警级别 1:Emergency 2:Warning 3:Notice
     */
    private Integer severity;

    /**
     * 是否禁用 0:启用 1:禁用
     */
    private Integer disabled;

    /**
     * prometheus for，单位:秒
     */
    private Integer promForDuration;

    /**
     * 规则配置JSON
     */
    private String ruleConfig;

    /**
     * promql表达式
     */
    private String promQl;

    /**
     * 执行频率，单位:秒
     */
    private Integer promEvalInterval;

    /**
     * 生效开始时间，格式:00:00
     */
    private String enableStime;

    /**
     * 生效结束时间，格式:23:59
     */
    private String enableEtime;

    /**
     * 生效日期，空格分割: 0 1 2 3 4 5 6
     */
    private String enableDaysOfWeek;

    /**
     * 是否仅本业务组生效 1:仅本业务组 0:全局
     */
    private Integer enableInBg;

    /**
     * 恢复时是否通知
     */
    private Integer notifyRecovered;

    /**
     * 通知渠道，空格分割: sms voice email dingtalk wecom
     */
    private String notifyChannels;

    /**
     * 通知组，空格分割: 233 43
     */
    private String notifyGroups;

    /**
     * 重复通知间隔，单位:分钟
     */
    private Integer notifyRepeatStep;

    /**
     * 最大通知次数，0表示不限制
     */
    private Integer notifyMaxNumber;

    /**
     * 恢复判定时长（触发后持续N秒未再触发则恢复），单位:秒
     */
    private Integer recoverDuration;

    /**
     * 回调地址，空格分割: http://a.com/api/x http://a.com/api/y
     */
    private String callbacks;

    /**
     * 预案链接
     */
    private String runbookUrl;

    /**
     * 附加标签，空格分割: service=n9e mod=api
     */
    private String appendTags;

    /**
     * 附加备注JSON
     */
    private String annotations;

    /**
     * 扩展配置JSON
     */
    private String extraConfig;

    /**
     * 创建时间（秒级时间戳）
     */
    private Long createAt;

    /**
     * 创建人
     */
    private String createBy;

    /**
     * 更新时间（秒级时间戳）
     */
    private Long updateAt;

    /**
     * 更新人
     */
    private String updateBy;

    /**
     * 业务拓展json
     */
    private String bizExtJson;

    /**
     * 通知人，空格分割
     */
    private String notifyUsers;

    /**
     * 规则来源（自定义告警规则、通过模板创建规则等）
     */
    private String source;

    /**
     * QL图形操作页面数据
     */
    private String promQlBuilder;

    /**
     * 是否启用分派策略
     */
    private Integer enableDispatchStrategy;

    /**
     * 通知转换规则
     */
    private String notifyTransformRule;

    /**
     * 通知模板ID
     */
    private Long notifyTemplateId;

    /**
     * 指标告警规则图形配置
     */
    private String metricAlertRuleBuilder;

    /**
     * 日志告警规则配置
     */
    private String logAlertRuleConfig;

    /**
     * 规则类型
     */
    private String ruleType;

    /**
     * 目标ID
     */
    private String targetId;

    /**
     * 绑定的分派策略ID
     */
    private Long dispatchStrategyId;
}
