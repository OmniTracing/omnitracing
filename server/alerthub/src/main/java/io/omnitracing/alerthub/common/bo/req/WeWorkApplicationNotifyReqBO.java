package io.omnitracing.alerthub.common.bo.req;

import lombok.Data;

import java.util.List;
import java.util.Set;

/**
 * @create 2024/10/11 16:45
 * @description 企业微信应用通知请求BO
 */
@Data
public class WeWorkApplicationNotifyReqBO {

    /**
     * 通知人名称集合
     */
    private List<String> toUsers;

    /**
     * 通知内容
     */
    private String content;
}
