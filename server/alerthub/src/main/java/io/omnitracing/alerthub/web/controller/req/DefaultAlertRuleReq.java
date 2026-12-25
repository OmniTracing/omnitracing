package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.util.List;

/**
 * 默认告警规则添加请求
 * @create 2024/7/4 20:44
 */
@Data
public class DefaultAlertRuleReq {

    /**
     * 服务名
     */
    List<String> serviceNameList;
}
