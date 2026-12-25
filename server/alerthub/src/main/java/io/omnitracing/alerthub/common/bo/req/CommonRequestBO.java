package io.omnitracing.alerthub.common.bo.req;

import io.omnitracing.alerthub.web.controller.req.UserInfoVO;
import lombok.Data;

/**
 * @create 2024/1/15 15:12
 * @description
 */
@Data
public class CommonRequestBO {

    private UserInfoVO userInfoVO;

    private String traceId;
}
