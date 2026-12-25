package io.omnitracing.observation.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

@Data
@TableName("obs_ai_diagnosis_rule")
public class DiagnosisRulePO implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 策略类型:运行时使用 TRIGGER_RULE;保留字段兼容历史数据
     */
    private String policyType;

    /**
     * 策略名称
     */
    private String name;

    /**
     * 是否启用
     */
    private Integer enabled;

    /**
     * 优先级
     */
    private Integer priority;

    /**
     * 条件组 JSON: {"logicOp":"AND","conditions":[{"key":"severity","oper":"IN","vals":["critical"]}]};logicOp=AND/OR,oper 取 common MatchConditionOperEnum name
     */
    private String conditions;

    /**
     * 动作:skip/proceed
     */
    private String action;

    /**
     * 备注描述
     */
    private String description;

    /**
     * 创建时间
     */
    private Date createdAt;

    /**
     * 更新时间
     */
    private Date updatedAt;
}
