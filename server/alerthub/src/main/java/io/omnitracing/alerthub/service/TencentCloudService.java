package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.web.controller.req.SlowSqlAdviceReqVO;
import io.omnitracing.alerthub.web.controller.resp.UserSqlAdviceVO;

/**
 * @date 2025/12/9
 * @description 腾讯云接口service
 */
public interface TencentCloudService {

    /**
     * 获取sql优化建议
     *
     * @param slowSqlAdviceReqVO
     * @return
     */
    UserSqlAdviceVO getUserSqlAdvice(SlowSqlAdviceReqVO slowSqlAdviceReqVO);
}
