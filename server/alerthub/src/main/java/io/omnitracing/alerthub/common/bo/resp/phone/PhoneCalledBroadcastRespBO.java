package io.omnitracing.alerthub.common.bo.resp.phone;

import io.omnitracing.alerthub.common.bo.resp.MopsPhoneAlertRespBO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * @date 2026/7/13
 * @description 电话通知-广播结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PhoneCalledBroadcastRespBO {

    /**
     * 每个用户对应的电话通知响应结果
     */
    private Map<String, MopsPhoneAlertRespBO> resultMap;
}
