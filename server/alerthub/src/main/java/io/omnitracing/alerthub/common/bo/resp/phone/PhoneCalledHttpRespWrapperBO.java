package io.omnitracing.alerthub.common.bo.resp.phone;

import lombok.Data;

/**
 * @date 2025/12/26
 * @description
 */
@Data
public class PhoneCalledHttpRespWrapperBO {

    /**
     * 电话通知响应详情
     */
    private PhoneCalledHttpRespBO response;

    private String status;
}
