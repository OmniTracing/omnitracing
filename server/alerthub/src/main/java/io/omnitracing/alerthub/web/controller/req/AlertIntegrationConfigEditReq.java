package io.omnitracing.alerthub.web.controller.req;

import io.omnitracing.alerthub.DatasourceEnum;
import io.omnitracing.alerthub.common.enums.ConfigStatusEnum;
import lombok.Data;

import java.io.Serializable;

/**
 * 集成中心-告警集成配置
 * @create 2024/2/28 15:10
 */
@Data
public class AlertIntegrationConfigEditReq implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * group ID
     */
    private Long groupId;

    /**
     * 数据源类型
     * @see DatasourceEnum#getCode()
     */
    private String datasourceType;

    /**
     * 集成名字
     */
    private String integrationName;

    /**
     * 状态
     * @see ConfigStatusEnum#getCode()
     */
    private String status;
}
