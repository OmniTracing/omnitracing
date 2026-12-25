package io.omnitracing.alerthub.web.controller.req;

import io.omnitracing.alerthub.DatasourceEnum;
import io.omnitracing.alerthub.common.enums.ConfigStatusEnum;
import lombok.Data;

import java.io.Serializable;

/**
 * @create 2024/2/28 15:18
 */
@Data
public class AlertGroupIntegrationPageReq extends PageQuery implements Serializable {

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
