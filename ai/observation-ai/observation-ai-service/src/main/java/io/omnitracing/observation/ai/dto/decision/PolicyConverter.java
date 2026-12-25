package io.omnitracing.observation.ai.dto.decision;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Policy DTO / 领域对象 / PO 转换器。
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 * @since M1.6 condition 回退 common 库:MatchCondition 字段对齐 common(key/oper/vals)
 */
public final class PolicyConverter {

    private PolicyConverter() {
    }

    public static DiagnosisPolicy toPolicy(PolicyType type, PolicyCreateRequest request) {
        if (request == null) {
            return null;
        }
        return DiagnosisPolicy.builder()
                .policyType(type)
                .name(request.getName())
                .enabled(true)
                .priority(request.getPriority() == null ? 100 : request.getPriority())
                .action(request.getAction())
                .description(request.getDescription())
                .conditionGroup(ConditionGroup.builder()
                        .logicOp(LogicOp.of(request.getLogicOp()))
                        .conditions(toMatchConditions(request.getConditions()))
                        .build())
                .build();
    }

    public static DiagnosisPolicy toPolicy(Long id, PolicyType type, PolicyUpdateRequest request) {
        if (request == null) {
            return null;
        }
        return DiagnosisPolicy.builder()
                .id(id)
                .policyType(type)
                .name(request.getName())
                // placeholder: management service 会读取现有记录并保留实际 enabled 状态
                .enabled(true)
                .priority(request.getPriority() == null ? 100 : request.getPriority())
                .action(request.getAction())
                .description(request.getDescription())
                .conditionGroup(ConditionGroup.builder()
                        .logicOp(LogicOp.of(request.getLogicOp()))
                        .conditions(toMatchConditions(request.getConditions()))
                        .build())
                .build();
    }

    public static List<MatchCondition> toMatchConditions(List<PolicyConditionRequest> conditions) {
        if (conditions == null) {
            return Collections.emptyList();
        }
        return conditions.stream()
                .map(PolicyConverter::toMatchCondition)
                .collect(Collectors.toList());
    }

    public static MatchCondition toMatchCondition(PolicyConditionRequest request) {
        if (request == null) {
            return null;
        }
        return MatchCondition.builder()
                .key(request.getKey())
                .oper(request.getOper())
                .vals(request.getVals())
                .build();
    }

    public static PolicyVO toVO(DiagnosisPolicy policy) {
        if (policy == null) {
            return null;
        }
        PolicyVO vo = new PolicyVO();
        vo.setId(policy.getId());
        vo.setPolicyType(policy.getPolicyType() == null ? null : policy.getPolicyType().getCode());
        vo.setName(policy.getName());
        vo.setEnabled(policy.isEnabled());
        vo.setPriority(policy.getPriority());
        vo.setLogicOp(policy.getConditionGroup() == null || policy.getConditionGroup().getLogicOp() == null
                ? null : policy.getConditionGroup().getLogicOp().getCode());
        vo.setAction(policy.getAction());
        vo.setDescription(policy.getDescription());
        return vo;
    }

    public static PolicyDetailVO toDetailVO(DiagnosisPolicy policy) {
        if (policy == null) {
            return null;
        }
        PolicyDetailVO vo = new PolicyDetailVO();
        vo.setId(policy.getId());
        vo.setPolicyType(policy.getPolicyType() == null ? null : policy.getPolicyType().getCode());
        vo.setName(policy.getName());
        vo.setEnabled(policy.isEnabled());
        vo.setPriority(policy.getPriority());
        vo.setLogicOp(policy.getConditionGroup() == null || policy.getConditionGroup().getLogicOp() == null
                ? null : policy.getConditionGroup().getLogicOp().getCode());
        vo.setAction(policy.getAction());
        vo.setDescription(policy.getDescription());
        vo.setConditions(toConditionVOs(policy.getConditionGroup() == null ? null : policy.getConditionGroup().getConditions()));
        return vo;
    }

    public static List<PolicyConditionVO> toConditionVOs(List<MatchCondition> conditions) {
        if (conditions == null) {
            return Collections.emptyList();
        }
        return conditions.stream()
                .map(PolicyConverter::toConditionVO)
                .collect(Collectors.toList());
    }

    public static PolicyConditionVO toConditionVO(MatchCondition condition) {
        if (condition == null) {
            return null;
        }
        PolicyConditionVO vo = new PolicyConditionVO();
        vo.setKey(condition.getKey());
        vo.setOper(condition.getOper());
        vo.setVals(condition.getVals());
        return vo;
    }

    public static List<PolicyVO> toVOList(List<DiagnosisPolicy> policies) {
        if (policies == null) {
            return Collections.emptyList();
        }
        return policies.stream()
                .map(PolicyConverter::toVO)
                .collect(Collectors.toList());
    }

    public static List<PolicyDetailVO> toDetailVOList(List<DiagnosisPolicy> policies) {
        if (policies == null) {
            return Collections.emptyList();
        }
        return policies.stream()
                .map(PolicyConverter::toDetailVO)
                .collect(Collectors.toList());
    }
}
