package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.web.controller.req.CommonConfigReqVO;
import io.omnitracing.alerthub.web.controller.resp.CommonConfigRespVO;

/**
 * @create 2024/4/3 15:03
 * @description
 */
public interface CommonConfigService {

    /**
     * 获取配置信息
     *
     * @param commonConfigReqVO
     * @return
     */
    CommonConfigRespVO getConfig(CommonConfigReqVO commonConfigReqVO);
}
