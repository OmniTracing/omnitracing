package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.web.controller.req.DispatchStrategyConfig;
import io.omnitracing.alerthub.web.controller.req.AlertDispatcherReqVO;
import io.omnitracing.alerthub.web.controller.resp.AlertStrategyBaseConfigInfoVO;
import io.omnitracing.alerthub.web.controller.resp.AlertStrategyConfigDetailRespVO;
import io.omnitracing.alerthub.web.controller.resp.AlertStrategyConfigRespVO;

import java.util.List;

/**
 * @create 2024/1/2 20:04
 * @description
 */
public interface AlertDispatcherService {

    /**
     * 策略内容列表展示
     *
     * @param alertDispatcherListReqVO
     * @return
     */
    List<AlertStrategyConfigRespVO> list(AlertDispatcherReqVO alertDispatcherListReqVO);

    /**
     * 新增策略配置
     *
     * @param reqVO
     * @return
     */
    Boolean add(DispatchStrategyConfig reqVO);

    /**
     * 更新策略配置
     *
     * @param reqVO
     * @return
     */
    Boolean update(DispatchStrategyConfig reqVO);

    /**
     * 单个策略配置查询
     *
     * @param strategyId
     * @return
     */
    AlertStrategyConfigDetailRespVO getOne(Long strategyId);

    /**
     * 更新策略状态
     * @param alertDispatcherReqVO
     * @return
     */
    Boolean updateStatus(AlertDispatcherReqVO alertDispatcherReqVO);

    /**
     * 更新策略执行顺序
     *
     * @param alertDispatcherReqVO
     * @return
     */
    Boolean updateOrderNo(AlertDispatcherReqVO alertDispatcherReqVO);

    /**
     * 查询基础配置
     *
     * @return
     */
    AlertStrategyBaseConfigInfoVO getBaseConfig(AlertDispatcherReqVO reqVO);

}
