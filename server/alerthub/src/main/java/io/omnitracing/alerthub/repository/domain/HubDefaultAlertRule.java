package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.Date;

/**
 * 默认告警生成记录表
 * @TableName hub_default_alert_rule
 */
@TableName(value ="hub_default_alert_rule")
@Data
@Accessors(chain = true)
public class HubDefaultAlertRule implements Serializable {

    /**
     * id
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 服务名
     */
    private String serviceName;

    /**
     * 模板规则ID
     */
    private Integer templateRuleId;

    /**
     * 规则ID
     */
    private Integer ruleId;

    /**
     * 规则名称，冗余字段，方便查看
     */
    private String ruleName;

    /**
     * 创建时间
     */
    private Date createAt;

    /**
     * 更新时间
     */
    private Date updateAt;

    /**
     * 删除标志,n、y
     */
    @TableLogic(value = "n", delval = "y")
    private String deleted;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}
