package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.repository.domain.AlertStrategyConfigPO;

import java.util.List;

/**
 * @create 2023/12/27 11:19
 * @description 告警配置service
 */
public interface AlertStrategyConfigService {

    /**
     * 按照顺序检索满足条件的告警策略
     *
     * @param activeIncident
     * @return
     */
    AlertStrategyConfigPO match(ActiveIncident activeIncident);

    /**
     * 控制台查询策略配置使用
     *
     * @param groupId
     * @param statusList
     * @param type
     * @return
     */
    List<AlertStrategyConfigPO> queryByGroupId(Long groupId, List<Integer> statusList, Integer type);

    /**
     * 查询业务组正在生效的策略
     *
     * @param groupId
     * @param type
     * @return
     */
    List<AlertStrategyConfigPO> queryValidStrategyByGroupId(Long groupId, Integer type);

    /**
     * 查询当前业务组的策略最大排序号
     *
     * @param groupId
     * @param type
     * @return
     */
    Integer queryMaxOrderNo(Integer groupId, Integer type);

    /**
     * 根据策略id查询
     *
     * @param strategyId
     * @return
     */
    AlertStrategyConfigPO queryByStrategyId(Long strategyId);


    /**
     * 新增告警配置
     *
     * @param alertStrategyConfigPO
     * @return
     */
    AlertStrategyConfigPO addOne(AlertStrategyConfigPO alertStrategyConfigPO);

    /**
     * 根据策略id更新配置
     *
     * @param alertStrategyConfigPO
     * @return
     */
    boolean updateByStrategyId(AlertStrategyConfigPO alertStrategyConfigPO);

    /**
     * 移除策略缓存
     *
     * @param groupId
     * @return
     */
    boolean removeGroupStrategyCache(Long groupId);

    /**
     * 查询使用特定模版的策略
     *
     * @param templateId
     * @return
     */
    List<AlertStrategyConfigPO> queryByTemplate(Long templateId);
}
