package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/4/3 15:03
 * @description
 */
@Data
public class CommonConfigReqVO {


    /**
     * 查询配置的list
     * @see io.omnitracing.alerthub.common.enums.CommonConfigCodeEnum
     */
    private List<Integer> codeList;
}
