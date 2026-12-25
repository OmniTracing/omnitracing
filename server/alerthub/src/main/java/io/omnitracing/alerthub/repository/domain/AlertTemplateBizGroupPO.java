package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * @create 2024/3/21 15:26
 * @description 告警模版业务组关联PO
 */
@Data
@TableName("hub_alert_template_biz_group")
public class AlertTemplateBizGroupPO extends BaseEntity{

    /**
     * 模版id
     */
    private Long templateId;

    /**
     * 业务组id
     */
    private Long bizGroupId;
}
