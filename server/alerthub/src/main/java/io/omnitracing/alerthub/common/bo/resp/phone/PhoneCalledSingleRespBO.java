package io.omnitracing.alerthub.common.bo.resp.phone;

import io.omnitracing.alerthub.common.bo.resp.MopsPhoneAlertRespBO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @date 2026/7/13
 * @description 电话通知-单播结果
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class PhoneCalledSingleRespBO {

    /**
     * 电话通知
     */
    private MopsPhoneAlertRespBO mopsPhoneAlertRespBO;

    /**
     * 接收人
     */
    private String receivers;
}
