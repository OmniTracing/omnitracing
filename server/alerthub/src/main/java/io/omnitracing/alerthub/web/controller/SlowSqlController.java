package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.TencentCloudService;
import io.omnitracing.alerthub.web.controller.req.SlowSqlAdviceReqVO;
import io.omnitracing.alerthub.web.controller.resp.UserSqlAdviceVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @date 2025/12/9
 * @description 慢SQL分析控制器
 */
@RestController
@RequestMapping("/slowSql")
@Slf4j
public class SlowSqlController {

    @Autowired
    private TencentCloudService tencentCloudService;

    @GetMapping("/getSqlAdvice")
    public BaseResponse<UserSqlAdviceVO> getSqlAdvice(SlowSqlAdviceReqVO slowSqlAdviceReqVO) {
        return BaseResponse.build(tencentCloudService.getUserSqlAdvice(slowSqlAdviceReqVO));
    }
}
