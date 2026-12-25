package io.omnitracing.alerthub.web.controller.resp;

import io.omnitracing.alerthub.common.enums.ConfigStatusEnum;
import lombok.Data;

/**
 * @create 2024/9/9 14:41
 */
@Data
public class HubDutyScheduleVO {

    /**
     * id
     */
    private Long id;

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 名称
     */
    private String name;

    /**
     * 状态
     * enabled: 启用
     * disabled: 停用
     * @see ConfigStatusEnum#getCode()
     */
    private String status;
}
