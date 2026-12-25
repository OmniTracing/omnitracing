package io.omnitracing.observation.ai.service;

import io.omnitracing.observation.ai.dto.decision.DiagnosisPolicy;
import io.omnitracing.observation.ai.dto.decision.PolicyType;

import java.util.List;

/**
 * 诊断触发规则服务。
 *
 * <p>提供触发规则的增删改查和决策链查询能力。
 * 启用策略每次从数据库读取，确保修改即时生效。</p>
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
public interface DiagnosisPolicyService {

    /**
     * 查询所有启用的诊断规则(按 priority 升序),并组装条件行。
     */
    List<DiagnosisPolicy> findEnabledRules();

    /**
     * 按 ID 查询策略(含条件行)。
     */
    DiagnosisPolicy getById(Long id);

    /**
     * 按类型列表查询(含条件行)。
     */
    List<DiagnosisPolicy> listByType(PolicyType type);

    /**
     * 创建策略(含条件行,事务)。
     */
    Long create(DiagnosisPolicy policy);

    /**
     * 更新策略(含条件行全量替换,事务)。
     */
    boolean update(DiagnosisPolicy policy);

    /**
     * 删除策略(级联删除条件行,事务)。
     */
    boolean delete(Long id);

    /**
     * 启停策略。
     */
    boolean toggleEnabled(Long id, boolean enabled);

    /**
     * 批量调整优先级:按传入 ID 顺序依次设置 priority=1,2,3...
     */
    boolean updatePriority(List<Long> ids);
}
