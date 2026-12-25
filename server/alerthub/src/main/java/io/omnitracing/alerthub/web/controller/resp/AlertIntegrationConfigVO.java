package io.omnitracing.alerthub.web.controller.resp;

import io.omnitracing.alerthub.common.enums.ConfigStatusEnum;
import lombok.Data;

/**
 * @create 2024/2/28 15:14
 */
@Data
public class AlertIntegrationConfigVO {

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 集成类型
     * (grafana, prometheus, cms, zabbix, webhook..)
     * @see io.omnitracing.alerthub.DatasourceEnum
     */
    private String datasourceType;

    /**
     * 集成类型名称
     */
    private String datasourceName;

    /**
     * 集成类型icon
     */
    private String datasourceIcon;

    /**
     * 归属业务组 id
     */
    private Long groupId;

    /**
     * 集成名称
     */
    private String integrationName;

    /**
     * 集成key
     */
    private String integrationKey;

    /**
     * 状态
     * @see ConfigStatusEnum
     */
    private String status;

    /**
     * 回调地址
     */
    private String webhook;
}
