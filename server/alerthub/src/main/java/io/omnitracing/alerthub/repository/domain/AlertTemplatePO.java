package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.alerthub.common.enums.AlertTemplateStatusEnum;
import lombok.Data;

/**
 * @create 2023/12/27 12:41
 * @description 告警模版
 */
@TableName("hub_alert_template")
@Data
public class AlertTemplatePO extends BaseEntity{

    /**
     * 使用模版的组别id
     */
    private Long groupId;

    /**
     * 模版名称
     */
    private String templateName;

    /**
     * 转换规则
     */
    private String transformRule;

    /**
     * 备注
     */
    private String remark;

    /**
     * 模版编辑类型
     * @see io.omnitracing.alerthub.common.enums.AlertTemplateEditTypeEnum
     */
    private Integer editType;

    /**
     * 模版适用的项目id集合
     */
    private String projectIds;


}
