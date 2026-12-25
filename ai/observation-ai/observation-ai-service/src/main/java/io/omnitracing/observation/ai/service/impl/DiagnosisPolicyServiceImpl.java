package io.omnitracing.observation.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.omnitracing.common.util.JsonUtils;
import io.omnitracing.observation.ai.dto.decision.ConditionGroup;
import io.omnitracing.observation.ai.dto.decision.DiagnosisPolicy;
import io.omnitracing.observation.ai.dto.decision.LogicOp;
import io.omnitracing.observation.ai.dto.decision.PolicyType;
import io.omnitracing.observation.ai.entity.DiagnosisRulePO;
import io.omnitracing.observation.ai.mapper.DiagnosisRuleMapper;
import io.omnitracing.observation.ai.service.DiagnosisPolicyService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * {@link DiagnosisPolicyService} 默认实现。
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 * @since M1.6 condition 回退 JSON 字段 + common 库
 */
@Slf4j
@Service
public class DiagnosisPolicyServiceImpl implements DiagnosisPolicyService {

    private static final ObjectMapper CONDITION_JSON_MAPPER = new ObjectMapper();

    @Resource
    private DiagnosisRuleMapper ruleMapper;

    @Override
    public List<DiagnosisPolicy> findEnabledRules() {
        return findEnabledByType(PolicyType.TRIGGER_RULE);
    }

    @Override
    public DiagnosisPolicy getById(Long id) {
        if (id == null) {
            return null;
        }
        DiagnosisRulePO po = ruleMapper.selectById(id);
        return po == null ? null : convert(po);
    }

    @Override
    public List<DiagnosisPolicy> listByType(PolicyType type) {
        QueryWrapper<DiagnosisRulePO> qw = new QueryWrapper<>();
        if (type != null) {
            qw.eq("policy_type", type.getCode());
        }
        qw.orderByAsc("priority", "id");
        List<DiagnosisRulePO> rules = ruleMapper.selectList(qw);
        if (rules == null || rules.isEmpty()) {
            return Collections.emptyList();
        }
        return rules.stream().map(this::convert).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(DiagnosisPolicy policy) {
        if (policy == null) {
            return null;
        }
        DiagnosisRulePO po = convert(policy);
        ruleMapper.insert(po);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(DiagnosisPolicy policy) {
        if (policy == null || policy.getId() == null) {
            return false;
        }
        DiagnosisRulePO po = convert(policy);
        return ruleMapper.updateById(po) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        if (id == null) {
            return false;
        }
        return ruleMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleEnabled(Long id, boolean enabled) {
        if (id == null) {
            return false;
        }
        DiagnosisRulePO po = new DiagnosisRulePO();
        po.setId(id);
        po.setEnabled(enabled ? 1 : 0);
        return ruleMapper.updateById(po) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePriority(List<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return false;
        }
        int priority = 1;
        for (Long id : ids) {
            if (id == null) {
                continue;
            }
            DiagnosisRulePO po = new DiagnosisRulePO();
            po.setId(id);
            po.setPriority(priority++);
            ruleMapper.updateById(po);
        }
        return true;
    }

    // ---------- PO ↔ Domain 转换 ----------

    private DiagnosisPolicy convert(DiagnosisRulePO po) {
        return DiagnosisPolicy.builder()
                .id(po.getId())
                .policyType(PolicyType.of(po.getPolicyType()))
                .name(po.getName())
                .enabled(Integer.valueOf(1).equals(po.getEnabled()))
                .priority(po.getPriority() == null ? 0 : po.getPriority())
                .action(po.getAction())
                .description(po.getDescription())
                .conditionGroup(parseConditionGroup(po.getId(), po.getConditions()))
                .build();
    }

    private DiagnosisRulePO convert(DiagnosisPolicy policy) {
        DiagnosisRulePO po = new DiagnosisRulePO();
        po.setId(policy.getId());
        po.setPolicyType(policy.getPolicyType() == null ? PolicyType.TRIGGER_RULE.getCode() : policy.getPolicyType().getCode());
        po.setName(policy.getName());
        po.setEnabled(policy.isEnabled() ? 1 : 0);
        po.setPriority(policy.getPriority());
        po.setAction(policy.getAction());
        po.setDescription(policy.getDescription());
        po.setConditions(serializeConditionGroup(policy.getConditionGroup()));
        return po;
    }

    /** 解析规则条件；空值为全匹配，非法 JSON 返回 null。 */
    private ConditionGroup parseConditionGroup(Long ruleId, String json) {
        if (json == null || json.trim().isEmpty()) {
            return matchAllGroup();
        }
        try {
            String trimmed = json.trim();
            JsonNode root = CONDITION_JSON_MAPPER.readTree(trimmed);
            if (!hasValidConditionsShape(root)) {
                log.error("[policy] invalid conditions structure, ruleId={}", ruleId);
                return null;
            }
            // 兼容两种 DB 存储格式:
            // 1. 数组格式(legacy): [{"key":"title","oper":"in","vals":[...]}]
            // 2. 对象格式(标准): {"logicOp":"AND","conditions":[...]}
            if (root.isArray()) {
                String wrappedJson = "{\"logicOp\":\"AND\",\"conditions\":" + trimmed + "}";
                ConditionGroup group = JsonUtils.toObject(wrappedJson, ConditionGroup.class);
                return normalizeParsedGroup(ruleId, group);
            }
            ConditionGroup group = JsonUtils.toObject(json, ConditionGroup.class);
            return normalizeParsedGroup(ruleId, group);
        } catch (Exception ex) {
            log.error("[policy] invalid conditions JSON, ruleId={}, cause={}",
                    ruleId, ex.getMessage());
            return null;
        }
    }

    private boolean hasValidConditionsShape(JsonNode root) {
        if (root == null) {
            return false;
        }
        if (root.isArray()) {
            return true;
        }
        return root.isObject()
                && root.has("conditions")
                && root.get("conditions").isArray();
    }

    private ConditionGroup normalizeParsedGroup(Long ruleId, ConditionGroup group) {
        if (group == null || group.getConditions() == null) {
            log.error("[policy] invalid conditions structure, ruleId={}", ruleId);
            return null;
        }
        if (group.getLogicOp() == null) {
            group.setLogicOp(LogicOp.AND);
        }
        return group;
    }

    private ConditionGroup matchAllGroup() {
        return ConditionGroup.builder()
                .logicOp(LogicOp.AND)
                .conditions(Collections.emptyList())
                .build();
    }

    /** {@link ConditionGroup} → conditions JSON;null 返回 null。 */
    private String serializeConditionGroup(ConditionGroup group) {
        if (group == null) {
            return null;
        }
        try {
            return JsonUtils.toString(group);
        } catch (Exception ex) {
            log.warn("[policy] serialize conditions JSON failed. cause={}", ex.getMessage());
            return null;
        }
    }

    /**
     * 根据类型实时查询启用的策略。
     *
     * <p>每次决策都访问数据库，确保规则修改在所有实例立即可见；
     * 使用 priority,id 稳定排序，保持首条命中语义。</p>
     *
     * @param type 策略类型
     * @return 启用策略列表
     */
    private List<DiagnosisPolicy> findEnabledByType(PolicyType type) {
        if (type == null) {
            return Collections.emptyList();
        }
        QueryWrapper<DiagnosisRulePO> query = new QueryWrapper<>();
        query.eq("policy_type", type.getCode())
                .eq("enabled", 1)
                .orderByAsc("priority", "id");
        List<DiagnosisRulePO> rows = ruleMapper.selectList(query);
        if (CollectionUtils.isEmpty(rows)) {
            return Collections.emptyList();
        }
        return rows.stream()
                .map(this::convert)
                .filter(policy -> policy.getConditionGroup() != null)
                .collect(Collectors.toList());
    }
}
