package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.HubDefaultAlertRuleService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.req.DefaultAlertRuleReq;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 默认兜底告警规则配置
 * @create 2024/7/4 20:43
 */
@RestController
@RequestMapping("/defaultAlertRule")
public class DefaultAlertRuleController {

    @Autowired
    private HubDefaultAlertRuleService hubDefaultAlertRuleService;

    @PostMapping("/add")
    public BaseResponse<Boolean> add(@RequestBody DefaultAlertRuleReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        List<String> serviceNameList = req.getServiceNameList();
        AssertUtils.isNotEmpty(serviceNameList, "服务名不能为空");
        for (String s : serviceNameList) {
            hubDefaultAlertRuleService.add(s);
        }
        return ApiRequestSession.createResponse(id -> BaseResponse.build(true));
    }

}
