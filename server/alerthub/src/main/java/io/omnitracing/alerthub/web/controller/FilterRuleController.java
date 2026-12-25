package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.cache.object.FlappingRuleConfig;
import io.omnitracing.alerthub.cache.object.GroupRuleConfig;
import io.omnitracing.alerthub.cache.object.InhibitRuleConfig;
import io.omnitracing.alerthub.cache.object.SilenceRuleConfig;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.impl.FilterRuleServiceImpl;
import io.omnitracing.alerthub.web.ApiRequestSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 业务组告警降噪配置处理
 */
@RestController()
@RequestMapping("/filter")
public class FilterRuleController {

    @Autowired
    private FilterRuleServiceImpl filterRuleService;


    /**
     * 查询聚合规则
     */
    @GetMapping("/group/rule")
    public BaseResponse<GroupRuleConfig> queryGroupConfig(@RequestParam("groupId") Long groupId) throws BizException {
        GroupRuleConfig config = filterRuleService.queryGroupRule(groupId);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(config));
    }

    /**
     * 更新业务组下告警聚合规则
     */
    @PostMapping("/group/rule/update")
    public BaseResponse<?> updateGroupRule(@RequestBody GroupRuleConfig config) throws BizException {
        filterRuleService.updateGroupRule(config);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 查询收敛规则
     */
    @GetMapping("/flapping/rule")
    public BaseResponse<FlappingRuleConfig> queryFlappingRule(@RequestParam("groupId") Long groupId) throws BizException {
        FlappingRuleConfig config = filterRuleService.queryFlappingRule(groupId);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(config));
    }

    /**
     * 更新业务组下告警收敛规则
     */
    @PostMapping("/flapping/rule/update")
    public BaseResponse<?> updateFlappingRule(@RequestBody FlappingRuleConfig config) throws BizException {
        filterRuleService.updateFlappingRule(config);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 查询抑制规则列表
     */
    @GetMapping("/inhibit/rule/list")
    public BaseResponse<List<InhibitRuleConfig>> queryInhibitRules(@RequestParam("groupId") Long groupId) throws BizException {
        List<InhibitRuleConfig> rules = filterRuleService.queryInhibitRules(groupId);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(rules));
    }

    /**
     * 创建抑制规则
     */
    @PostMapping("/inhibit/rule/create")
    public BaseResponse<?> createInhibitRule(@RequestBody InhibitRuleConfig config) throws BizException {
        filterRuleService.insertInhibitRule(config);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 更新抑制规则
     */
    @PostMapping("/inhibit/rule/update")
    public BaseResponse<?> updateInhibitRule(@RequestBody InhibitRuleConfig config) throws BizException {
        filterRuleService.updateInhibitRule(config);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 删除抑制规则
     */
    @PostMapping("/inhibit/rule/{ruleId}/delete")
    public BaseResponse<?> deleteInhibitRule(@PathVariable Long ruleId) throws BizException {
        filterRuleService.deleteInhibitRule(ruleId);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 启用抑制规则
     */
    @PostMapping("/inhibit/rule/{ruleId}/enable")
    public BaseResponse<?> enableInhibitRule(@PathVariable long ruleId) throws BizException {
        filterRuleService.updateInhibitRuleStatus(ruleId, true);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 启用抑制规则
     */
    @PostMapping("/inhibit/rule/{ruleId}/disable")
    public BaseResponse<?> disableInhibitRule(@PathVariable long ruleId) throws BizException {
        filterRuleService.updateInhibitRuleStatus(ruleId, false);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 创建静默规则
     */
    @PostMapping("/silence/rule/create")
    public BaseResponse<?> createSilenceRule(@RequestBody SilenceRuleConfig config) throws BizException {
        filterRuleService.insertSilenceRule(config);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 更新静默规则
     */
    @PostMapping("/silence/rule/update")
    public BaseResponse<?> updateSilenceRule(@RequestBody SilenceRuleConfig config) throws BizException {
        filterRuleService.updateSilenceRule(config);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 删除静默规则
     */
    @PostMapping("/silence/rule/{ruleId}/delete")
    public BaseResponse<?> deleteSilenceRule(@PathVariable Long ruleId) throws BizException {
        filterRuleService.deleteSilenceRule(ruleId);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 查询静默规则列表
     */
    @GetMapping("/silence/rule/list")
    public BaseResponse<List<SilenceRuleConfig>> querySilenceRules(@RequestParam("groupId") Long groupId) throws BizException {
        List<SilenceRuleConfig> rules = filterRuleService.querySilenceRules(groupId);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(rules));
    }

    /**
     * 启用静默规则
     */
    @PostMapping("/silence/rule/{ruleId}/enable")
    public BaseResponse<?> enableSilenceRule(@PathVariable long ruleId) throws BizException {
        filterRuleService.updateSilenceRuleStatus(ruleId, true);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 禁用静默规则
     */
    @PostMapping("/silence/rule/{ruleId}/disable")
    public BaseResponse<?> disableSilenceRule(@PathVariable long ruleId) throws BizException {
        filterRuleService.updateSilenceRuleStatus(ruleId, false);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

}
