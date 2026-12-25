package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.cache.object.FlappingRuleConfig;
import io.omnitracing.alerthub.cache.object.GroupRuleConfig;
import io.omnitracing.alerthub.cache.object.InhibitRuleConfig;
import io.omnitracing.alerthub.cache.object.SilenceRuleConfig;
import io.omnitracing.alerthub.exception.BizException;

import java.util.List;

public interface FilterRuleService {

    /**
     * 查询业务组降噪配置规则
     */
    GroupRuleConfig queryGroupRule(long groupId) throws BizException;

    /**
     * 更新业务组降噪规则
     */
    void updateGroupRule(GroupRuleConfig config) throws BizException;

    /**
     * 查询业务组告警收敛配置规则
     */
    FlappingRuleConfig queryFlappingRule(long groupId) throws BizException;

    /**
     * 更新告警收敛规则
     */
    void updateFlappingRule(FlappingRuleConfig config) throws BizException;

    /**
     * 新增告警抑制规则
     */
    void insertInhibitRule(InhibitRuleConfig config) throws BizException;

    /**
     * 删除告警抑制规则
     */
    void deleteInhibitRule(Long ruleId) throws BizException;

    /**
     * 查询告警抑制规则
     */
    List<InhibitRuleConfig> queryInhibitRules(long groupId)  throws BizException;

    /**
     * 更新告警抑制规则
     */
    void updateInhibitRule(InhibitRuleConfig config) throws BizException;

    /**
     * 启用/禁用告警抑制规则
     */
    void updateInhibitRuleStatus(long ruleId, boolean enable) throws BizException;


    /**
     * 新增静默规则
     */
    void insertSilenceRule(SilenceRuleConfig config) throws BizException;

    /**
     * 删除静默规则
     */
    void deleteSilenceRule(Long ruleId) throws BizException;

    /**
     * 获取静默规则列表
     */
    List<SilenceRuleConfig> querySilenceRules(long groupId) throws BizException;


    /**
     * 更新静默规则
     */
    void updateSilenceRule(SilenceRuleConfig config) throws BizException;

    /**
     * 启用/禁用静默规则
     * @throws BizException
     */
    void updateSilenceRuleStatus(long ruleId, boolean enable) throws BizException;

}
