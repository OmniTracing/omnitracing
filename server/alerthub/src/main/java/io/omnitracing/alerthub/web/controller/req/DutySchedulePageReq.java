package io.omnitracing.alerthub.web.controller.req;

import io.omnitracing.alerthub.common.enums.ConfigStatusEnum;
import lombok.Data;

import java.io.Serializable;

/**
 * @create 2024/9/9 14:31
 */
@Data
public class DutySchedulePageReq extends PageQuery implements Serializable {

    /**
     * group ID
     */
    private Long groupId;

    /**
     * 名称
     */
    private String name;

    /**
     * 状态
     *
     * @see ConfigStatusEnum#getCode()
     */
    private String status;
}
