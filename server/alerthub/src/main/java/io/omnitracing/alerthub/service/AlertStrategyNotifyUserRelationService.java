package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.repository.domain.AlertStrategyNotifyUserRelationPO;
import io.omnitracing.alerthub.web.controller.req.ChangeFollowerReqVO;

import java.util.List;

/**
 * @create 2023/12/27 16:44
 * @description 告警策略关联人service
 */
public interface AlertStrategyNotifyUserRelationService {

    /**
     * 按策略id查询相关负责人
     *
     * @param strategyId
     * @return
     */
    List<AlertStrategyNotifyUserRelationPO> queryByStrategyId(Long strategyId);

    /**
     * 根据策略id和告警等级查询
     *
     * @param strategyId
     * @param level
     * @return
     */
    List<AlertStrategyNotifyUserRelationPO> queryByStrategyIdAndLevel(Long strategyId, Integer level);

    /**
     * 批量插入告警绑定记录
     *
     * @param alertStrategyNotifyUserRelationPOS
     * @return
     */
    boolean batchInsert(List<AlertStrategyNotifyUserRelationPO> alertStrategyNotifyUserRelationPOS);

    /**
     * 批量删除
     *
     * @param strategyId
     * @return
     */
    boolean deleteByStrategyId(Long strategyId);

    /**
     * 刷新策略关联缓存
     *
     * @param strategyId
     * @param level
     * @return
     */
    boolean removeCache(Long strategyId,Integer level);

    /**
     * 更新故障的当前跟进人
     *
     * @param changeFollowerReqVO
     * @return
     */
    boolean changeIncidentFollower(ChangeFollowerReqVO changeFollowerReqVO);
}
