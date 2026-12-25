package io.omnitracing.observation.ai.service;

import io.omnitracing.observation.ai.dto.decision.PolicyCreateRequest;
import io.omnitracing.observation.ai.dto.decision.PolicyDetailVO;
import io.omnitracing.observation.ai.dto.decision.PolicyUpdateRequest;
import io.omnitracing.observation.ai.dto.decision.RuleMetadataVO;
import io.omnitracing.observation.ai.dto.decision.RulePageQuery;
import io.omnitracing.observation.ai.dto.decision.RulePageResult;
import io.omnitracing.observation.ai.dto.decision.RuleSimulationRequest;
import io.omnitracing.observation.ai.dto.decision.RuleSimulationResult;
import io.omnitracing.observation.ai.dto.decision.RuleValidationResult;

import java.util.List;

/**
 * 诊断触发规则管理服务。
 *
 * <p>所有方法保证目标策略类型为 {@code TRIGGER_RULE}。
 * 与 {@link DiagnosisPolicyService} 的通用 CRUD 不同,本接口封装了
 * 类型校验、规范化、matchAll 一致性、删除保护等业务规则。</p>
 *
 * @since M2.0 (Story diagnosis-trigger-rule-management Phase 2)
 */
public interface DiagnosisRuleManagementService {

    /**
     * 创建触发规则。
     *
     * @param request 创建请求
     * @return 新规则 ID
     */
    Long createRule(PolicyCreateRequest request);

    /**
     * 更新触发规则(保留原有 enabled 状态)。
     *
     * @param id      规则 ID
     * @param request 更新请求
     * @return 更新后的规则详情
     */
    PolicyDetailVO updateRule(Long id, PolicyUpdateRequest request);

    /**
     * 删除触发规则。
     *
     * <p>若待删除的是最后一个启用的 matchAll(恒真)规则且 {@code confirmed==false},
     * 抛出 BusinessException(code=RULE_FALLBACK_CONFIRM_REQUIRED)。</p>
     *
     * @param id        规则 ID
     * @param confirmed 是否确认删除兜底规则
     * @return 删除是否成功
     */
    boolean deleteRule(Long id, boolean confirmed);

    /**
     * 启停触发规则。
     *
     * @param id      规则 ID
     * @param enabled 是否启用
     * @return 更新后的规则详情
     */
    PolicyDetailVO toggleEnabled(Long id, boolean enabled);

    /**
     * 批量排序触发规则。
     *
     * @param ids 按目标顺序排列的规则 ID 列表
     * @return 排序后的规则详情列表
     */
    List<PolicyDetailVO> sortRules(List<Long> ids);

    /**
     * 复制触发规则(name 追加"-副本",enabled=false,priority 紧随原规则)。
     *
     * @param id 原规则 ID
     * @return 新规则详情
     */
    PolicyDetailVO copyRule(Long id);

    /**
     * 分页查询触发规则。
     *
     * @param query 查询参数(keyword/enabled/action/pageNo/pageSize)
     * @return 分页结果
     */
    RulePageResult<PolicyDetailVO> pageRules(RulePageQuery query);

    /**
     * 返回规则元数据(字段目录、动作选项、逻辑算子、分页默认值)。
     *
     * @return 元数据视图
     */
    RuleMetadataVO getMetadata();

    /**
     * 校验候选规则(冲突分析)。
     *
     * @param request    候选规则请求
     * @param existingId 编辑场景下当前规则 ID(排除自身),创建场景传 null
     * @return 校验结果
     */
    RuleValidationResult validateRule(PolicyCreateRequest request, Long existingId);

    /**
     * 模拟候选规则在指定优先级位置对给定 incident 的命中情况(不落库)。
     *
     * @param request 模拟请求(候选规则 + 目标优先级 + incident)
     * @return 模拟结果
     */
    RuleSimulationResult simulate(RuleSimulationRequest request);

    /**
     * 批量启停触发规则(原子操作:任一 ID 无效则全部回滚)。
     *
     * @param ids     规则 ID 列表
     * @param enabled 目标启用状态
     */
    void batchToggleEnabled(List<Long> ids, boolean enabled);
}
