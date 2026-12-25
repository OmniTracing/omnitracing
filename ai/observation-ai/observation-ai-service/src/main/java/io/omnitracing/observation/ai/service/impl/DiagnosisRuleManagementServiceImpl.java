package io.omnitracing.observation.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.omnitracing.common.base.exception.BusinessException;
import io.omnitracing.common.util.JsonUtils;
import io.omnitracing.observation.ai.dto.decision.ConditionGroup;
import io.omnitracing.observation.ai.dto.decision.DiagnosisPolicy;
import io.omnitracing.observation.ai.dto.decision.LogicOp;
import io.omnitracing.observation.ai.dto.decision.MatchCondition;
import io.omnitracing.observation.ai.dto.decision.PolicyConditionRequest;
import io.omnitracing.observation.ai.dto.decision.PolicyConverter;
import io.omnitracing.observation.ai.dto.decision.PolicyCreateRequest;
import io.omnitracing.observation.ai.dto.decision.PolicyDetailVO;
import io.omnitracing.observation.ai.dto.decision.PolicyType;
import io.omnitracing.observation.ai.dto.decision.PolicyUpdateRequest;
import io.omnitracing.observation.ai.dto.decision.RuleMetadataVO;
import io.omnitracing.observation.ai.dto.decision.RuleNormalizer;
import io.omnitracing.observation.ai.dto.decision.RuleConditionEvaluator;
import io.omnitracing.observation.ai.dto.decision.RulePageQuery;
import io.omnitracing.observation.ai.dto.decision.RulePageResult;
import io.omnitracing.observation.ai.dto.decision.RuleSimulationRequest;
import io.omnitracing.observation.ai.dto.decision.RuleSimulationResult;
import io.omnitracing.observation.ai.dto.decision.RuleValidationIssue;
import io.omnitracing.observation.ai.dto.decision.RuleValidationResult;
import io.omnitracing.observation.ai.entity.DiagnosisRulePO;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.mapper.DiagnosisRuleMapper;
import io.omnitracing.observation.ai.service.ConditionEvaluator;
import io.omnitracing.observation.ai.service.DiagnosisPolicyService;
import io.omnitracing.observation.ai.service.DiagnosisRuleManagementService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@link DiagnosisRuleManagementService} 默认实现。
 *
 * <p>所有方法保证目标策略类型为 {@code TRIGGER_RULE}。封装了类型校验、
 * 规范化、matchAll 一致性、删除兜底保护、复制、分页、元数据、冲突校验、
 * 模拟、批量启停等业务规则。</p>
 *
 * @since M2.0 (Story diagnosis-trigger-rule-management Phase 2)
 * @since M2.0 Phase 3-7 新增分页/元数据/校验/模拟/批量启停
 */
// allow: SIZE_OK - 单一 Service 实现,方法均为同一业务域的 CRUD/查询/校验/模拟,拆分会增加不必要的类跳转
@Slf4j
@Service
public class DiagnosisRuleManagementServiceImpl implements DiagnosisRuleManagementService {

    private static final int MAX_RULE_NAME_CODE_POINTS = 128;
    private static final String COPY_NAME_SUFFIX = "-副本";
    private static final ObjectMapper CONDITION_JSON_MAPPER = new ObjectMapper();

    @Resource
    private DiagnosisPolicyService policyService;

    @Resource
    private DiagnosisRuleMapper ruleMapper;

    @Resource
    private RuleFieldCatalog fieldCatalog;

    @Resource
    private ConditionEvaluator evaluator;

    @Override
    public Long createRule(PolicyCreateRequest request) {
        AssertUtils.notNull(request, "request is null");
        validateForWrite(request, null);

        String action = RuleNormalizer.normalizeAction(request.getAction());
        request.setAction(action);

        String logicOp = RuleNormalizer.normalizeLogicOp(request.getLogicOp());
        request.setLogicOp(logicOp);

        validateMatchAllConsistency(request.getMatchAll(), request.getConditions());

        if (Boolean.TRUE.equals(request.getMatchAll())) {
            request.setLogicOp(LogicOp.AND.getCode());
            request.setConditions(Collections.emptyList());
        } else {
            request.setConditions(RuleNormalizer.normalizeConditions(request.getConditions()));
            validateNoEmptyVals(request.getConditions());
        }

        DiagnosisPolicy policy = PolicyConverter.toPolicy(PolicyType.TRIGGER_RULE, request);
        return policyService.create(policy);
    }

    @Override
    public PolicyDetailVO updateRule(Long id, PolicyUpdateRequest request) {
        AssertUtils.notNull(id, "id is null");
        AssertUtils.notNull(request, "request is null");

        DiagnosisPolicy existing = requireTriggerRule(id);

        validateForWrite(toCreateRequest(request), id);

        String action = RuleNormalizer.normalizeAction(request.getAction());
        request.setAction(action);

        String logicOp = RuleNormalizer.normalizeLogicOp(request.getLogicOp());
        request.setLogicOp(logicOp);

        validateMatchAllConsistency(request.getMatchAll(), request.getConditions());

        if (Boolean.TRUE.equals(request.getMatchAll())) {
            request.setLogicOp(LogicOp.AND.getCode());
            request.setConditions(Collections.emptyList());
        } else {
            request.setConditions(RuleNormalizer.normalizeConditions(request.getConditions()));
            validateNoEmptyVals(request.getConditions());
        }

        DiagnosisPolicy policy = PolicyConverter.toPolicy(id, PolicyType.TRIGGER_RULE, request);
        policy.setEnabled(existing.isEnabled());

        policyService.update(policy);

        return loadRuleDetail(id);
    }

    @Override
    public boolean deleteRule(Long id, boolean confirmed) {
        AssertUtils.notNull(id, "id is null");

        DiagnosisPolicy existing = requireTriggerRule(id);

        if (existing.isEnabled() && RuleNormalizer.isMatchAll(existing.getConditionGroup())) {
            List<DiagnosisPolicy> rules = policyService.listByType(PolicyType.TRIGGER_RULE);
            long enabledMatchAllCount = rules.stream()
                    .filter(DiagnosisPolicy::isEnabled)
                    .filter(r -> RuleNormalizer.isMatchAll(r.getConditionGroup()))
                    .count();
            if (enabledMatchAllCount <= 1 && !confirmed) {
                throw new BusinessException("RULE_FALLBACK_CONFIRM_REQUIRED",
                        "deleting the last enabled match-all rule requires confirmation (confirmed=true)");
            }
        }

        return policyService.delete(id);
    }

    @Override
    public PolicyDetailVO toggleEnabled(Long id, boolean enabled) {
        AssertUtils.notNull(id, "id is null");

        requireTriggerRule(id);

        policyService.toggleEnabled(id, enabled);

        return loadRuleDetail(id);
    }

    @Override
    public List<PolicyDetailVO> sortRules(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("RULE_SORT_EMPTY", "ids is empty");
        }

        for (Long id : ids) {
            AssertUtils.notNull(id, "id in ids is null");
        }

        Set<Long> idSet = new HashSet<>(ids);
        if (idSet.size() != ids.size()) {
            throw new BusinessException("RULE_SORT_DUPLICATE_ID", "ids contains duplicates");
        }

        List<DiagnosisPolicy> rules = policyService.listByType(PolicyType.TRIGGER_RULE);
        Set<Long> triggerRuleIds = rules.stream()
                .map(DiagnosisPolicy::getId)
                .collect(Collectors.toSet());

        if (!triggerRuleIds.equals(idSet)) {
            throw new BusinessException("RULE_SORT_SET_MISMATCH",
                    "ids do not match current trigger rules: expected=" + triggerRuleIds.size()
                            + ", actual=" + idSet.size());
        }

        policyService.updatePriority(ids);

        List<DiagnosisPolicy> sorted = policyService.listByType(PolicyType.TRIGGER_RULE);
        return loadRuleDetails(sorted);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PolicyDetailVO copyRule(Long id) {
        AssertUtils.notNull(id, "id is null");

        DiagnosisPolicy existing = requireTriggerRule(id);
        if (existing.getConditionGroup() == null) {
            throw new BusinessException("RULE_INVALID_CONDITIONS",
                    "rule " + id + " has invalid conditions and cannot be copied");
        }

        // Build the copy PO directly so insert and priority re-normalization stay
        // in the same transaction.
        DiagnosisRulePO copyPO = new DiagnosisRulePO();
        copyPO.setPolicyType(PolicyType.TRIGGER_RULE.getCode());
        copyPO.setName(buildCopyName(existing.getName()));
        copyPO.setEnabled(0); // disabled by default
        copyPO.setPriority(existing.getPriority()); // temporary, will be re-normalized
        copyPO.setAction(existing.getAction());
        copyPO.setDescription(existing.getDescription());
        copyPO.setConditions(serializeConditionGroup(existing.getConditionGroup()));
        ruleMapper.insert(copyPO);
        Long copyId = copyPO.getId();

        // Re-normalize: insert copy immediately after source in priority order.
        // listByType will include the newly inserted copy; skip it during iteration
        // and place it explicitly after the source to avoid duplicate IDs.
        List<DiagnosisPolicy> allRules = policyService.listByType(PolicyType.TRIGGER_RULE);
        List<Long> orderedIds = new ArrayList<>();
        for (DiagnosisPolicy rule : allRules) {
            if (rule.getId().equals(copyId)) {
                continue;
            }
            orderedIds.add(rule.getId());
            if (rule.getId().equals(id)) {
                orderedIds.add(copyId);
            }
        }
        policyService.updatePriority(orderedIds);

        return loadRuleDetail(copyId);
    }

    // ---------- Phase 3: 分页 ----------

    @Override
    public RulePageResult<PolicyDetailVO> pageRules(RulePageQuery query) {
        AssertUtils.notNull(query, "query is null");
        int pageNo = query.getPageNo() == null ? 1 : query.getPageNo();
        int pageSize = query.getPageSize() == null ? 20 : query.getPageSize();
        if (pageNo < 1) {
            throw new BusinessException("RULE_INVALID_PAGE_NO", "pageNo must be >= 1, got " + pageNo);
        }
        if (pageSize < 1 || pageSize > 100) {
            throw new BusinessException("RULE_INVALID_PAGE_SIZE",
                    "pageSize must be between 1 and 100, got " + pageSize);
        }

        Page<DiagnosisRulePO> page = new Page<>(pageNo, pageSize);
        QueryWrapper<DiagnosisRulePO> wrapper = new QueryWrapper<>();
        wrapper.eq("policy_type", PolicyType.TRIGGER_RULE.getCode());

        if (query.getKeyword() != null && !query.getKeyword().trim().isEmpty()) {
            wrapper.like("name", query.getKeyword().trim());
        }
        if (query.getEnabled() != null) {
            wrapper.eq("enabled", query.getEnabled() ? 1 : 0);
        }
        if (query.getAction() != null && !query.getAction().trim().isEmpty()) {
            wrapper.eq("action", query.getAction().trim());
        }
        wrapper.orderByAsc("priority", "id");

        Page<DiagnosisRulePO> result = ruleMapper.selectPage(page, wrapper);

        List<PolicyDetailVO> records = result.getRecords().stream()
                .map(this::poToDetailVO)
                .collect(Collectors.toList());

        List<PolicyDetailVO> warningContext = toWarningDetails(
                policyService.listByType(PolicyType.TRIGGER_RULE));
        computeWarnings(records, warningContext.isEmpty() ? records : warningContext);

        RulePageResult<PolicyDetailVO> pageResult = new RulePageResult<>();
        pageResult.setRecords(records);
        pageResult.setTotal(result.getTotal());
        pageResult.setPageNo(pageNo);
        pageResult.setPageSize(pageSize);
        pageResult.setPages(result.getPages());
        return pageResult;
    }

    // ---------- Phase 4: 元数据 ----------

    @Override
    public RuleMetadataVO getMetadata() {
        RuleMetadataVO vo = new RuleMetadataVO();

        List<RuleMetadataVO.FieldDef> fieldDefs = fieldCatalog.getMetadata().stream()
                .map(desc -> {
                    RuleMetadataVO.FieldDef fd = new RuleMetadataVO.FieldDef();
                    fd.setKey(desc.getKey());
                    fd.setLabel(desc.getLabel());
                    fd.setValueType(desc.getValueType() == null ? null : desc.getValueType().name());
                    fd.setOperators(new ArrayList<>(desc.getAllowedOperators()));
                    fd.setMinValues(desc.getMinValues());
                    fd.setMultiple(desc.isMultiple());
                    fd.setCustomKey(desc.isCustomKey());
                    return fd;
                })
                .collect(Collectors.toList());
        vo.setFields(fieldDefs);

        List<RuleMetadataVO.Option> actions = new ArrayList<>();
        actions.add(buildOption("proceed", "触发诊断"));
        actions.add(buildOption("skip", "跳过诊断"));
        vo.setActions(actions);

        List<String> logicOperators = new ArrayList<>();
        logicOperators.add("AND");
        logicOperators.add("OR");
        vo.setLogicOperators(logicOperators);

        vo.setPageSizeDefault(20);
        vo.setPageSizeMax(100);
        return vo;
    }

    // ---------- Phase 5: 冲突校验 ----------

    @Override
    public RuleValidationResult validateRule(PolicyCreateRequest request, Long existingId) {
        AssertUtils.notNull(request, "request is null");
        List<RuleValidationIssue> issues = new ArrayList<>();

        // --- ERROR: 基础字段校验 ---
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            issues.add(RuleValidationIssue.builder()
                    .code("RULE_INVALID_NAME").severity("ERROR").fieldPath("name")
                    .message("规则名称不能为空").build());
        }

        String action = null;
        if (request.getAction() == null || request.getAction().trim().isEmpty()) {
            issues.add(RuleValidationIssue.builder()
                    .code("RULE_INVALID_ACTION").severity("ERROR").fieldPath("action")
                    .message("非法动作: " + request.getAction() + ", 允许: skip/proceed").build());
        } else {
            try {
                action = RuleNormalizer.normalizeAction(request.getAction());
            } catch (BusinessException ex) {
                issues.add(RuleValidationIssue.builder()
                        .code("RULE_INVALID_ACTION").severity("ERROR").fieldPath("action")
                        .message("非法动作: " + request.getAction() + ", 允许: skip/proceed").build());
            }
        }

        String logicOp = null;
        boolean isMatchAll = Boolean.TRUE.equals(request.getMatchAll());
        if (!isMatchAll) {
            if (request.getLogicOp() == null || request.getLogicOp().trim().isEmpty()) {
                issues.add(RuleValidationIssue.builder()
                        .code("RULE_INVALID_LOGIC_OP").severity("ERROR").fieldPath("logicOp")
                        .message("非法逻辑算子: " + request.getLogicOp() + ", 允许: AND/OR").build());
            } else {
                try {
                    logicOp = RuleNormalizer.normalizeLogicOp(request.getLogicOp());
                } catch (BusinessException ex) {
                    issues.add(RuleValidationIssue.builder()
                            .code("RULE_INVALID_LOGIC_OP").severity("ERROR").fieldPath("logicOp")
                            .message("非法逻辑算子: " + request.getLogicOp() + ", 允许: AND/OR").build());
                }
            }
        }

        if (request.getPriority() == null || request.getPriority() <= 0) {
            issues.add(RuleValidationIssue.builder()
                    .code("RULE_INVALID_PRIORITY").severity("ERROR").fieldPath("priority")
                    .message("优先级必须为正整数: " + request.getPriority()).build());
        }

        boolean hasConditions = !CollectionUtils.isEmpty(request.getConditions());
        if (isMatchAll && hasConditions) {
            issues.add(RuleValidationIssue.builder()
                    .code("RULE_MATCH_ALL_WITH_CONDITIONS").severity("ERROR").fieldPath("conditions")
                    .message("matchAll=true 时条件必须为空").build());
        }
        if (!isMatchAll && !hasConditions) {
            issues.add(RuleValidationIssue.builder()
                    .code("RULE_CONDITION_REQUIRED").severity("ERROR").fieldPath("conditions")
                    .message("matchAll=false 时条件不能为空").build());
        }

        // Per-condition validation (field / operator / values)
        if (hasConditions && !isMatchAll) {
            List<PolicyConditionRequest> conditions = request.getConditions();
            for (int i = 0; i < conditions.size(); i++) {
                PolicyConditionRequest c = conditions.get(i);
                if (c == null) {
                    issues.add(RuleValidationIssue.builder()
                            .code("RULE_INVALID_FIELD").severity("ERROR")
                            .fieldPath("conditions[" + i + "]")
                            .message("条件 " + i + " 为空").build());
                    continue;
                }
                if (c.getKey() == null || c.getKey().trim().isEmpty()
                        || !fieldCatalog.isSupportedField(c.getKey().trim())) {
                    issues.add(RuleValidationIssue.builder()
                            .code("RULE_INVALID_FIELD").severity("ERROR")
                            .fieldPath("conditions[" + i + "].key")
                            .message("条件 " + i + " 字段非法: " + c.getKey()).build());
                    continue;
                }
                if (c.getOper() == null || c.getOper().trim().isEmpty()
                        || !fieldCatalog.isSupportedOperator(c.getKey().trim(), c.getOper().trim())) {
                    issues.add(RuleValidationIssue.builder()
                            .code("RULE_INVALID_OPERATOR").severity("ERROR")
                            .fieldPath("conditions[" + i + "].oper")
                            .message("条件 " + i + " 算子非法: " + c.getOper()).build());
                }
                RuleFieldCatalog.RuleFieldDescriptor descriptor = fieldCatalog.getField(c.getKey().trim());
                if (hasInvalidValues(c.getVals(), descriptor)) {
                    issues.add(RuleValidationIssue.builder()
                            .code("RULE_INVALID_VALUES").severity("ERROR")
                            .fieldPath("conditions[" + i + "].vals")
                            .message("条件 " + i + " 值列表为空").build());
                }
            }
        }

        // 有 ERROR 时跳过冲突检测
        if (hasErrors(issues)) {
            return RuleValidationResult.builder().valid(false).issues(issues).build();
        }

        // --- WARNING: 冲突检测 ---
        PolicyCreateRequest normalized = buildNormalizedForValidation(request, action, logicOp, isMatchAll);
        DiagnosisPolicy candidatePolicy = PolicyConverter.toPolicy(PolicyType.TRIGGER_RULE, normalized);
        String candidateSignature = RuleNormalizer.normalizeSignature(candidatePolicy);
        int candidatePriority = normalized.getPriority() == null ? 100 : normalized.getPriority();

        List<DiagnosisPolicy> existingRules = policyService.listByType(PolicyType.TRIGGER_RULE);
        for (DiagnosisPolicy existing : existingRules) {
            if (existingId != null && existingId.equals(existing.getId())) {
                continue;
            }
            String existingSig = RuleNormalizer.normalizeSignature(existing);

            if (candidateSignature.equals(existingSig)) {
                if (action != null && action.equals(existing.getAction())) {
                    issues.add(RuleValidationIssue.builder()
                            .code("RULE_DUPLICATE").severity("WARNING")
                            .fieldPath("conditions")
                            .relatedRuleId(existing.getId())
                            .message("条件与规则 #" + existing.getId() + " (" + existing.getName() + ") 完全相同").build());
                } else {
                    issues.add(RuleValidationIssue.builder()
                            .code("RULE_ACTION_CONFLICT").severity("WARNING")
                            .fieldPath("action")
                            .relatedRuleId(existing.getId())
                            .message("条件与规则 #" + existing.getId() + " 相同但动作不同").build());
                }
            }

            if (existing.getPriority() == candidatePriority) {
                issues.add(RuleValidationIssue.builder()
                        .code("RULE_PRIORITY_CONFLICT").severity("WARNING").fieldPath("priority")
                        .relatedRuleId(existing.getId())
                        .message("优先级与规则 #" + existing.getId() + " 相同").build());
            }

            if (existing.isEnabled() && RuleNormalizer.isMatchAll(existing.getConditionGroup())
                    && existing.getPriority() < candidatePriority) {
                issues.add(RuleValidationIssue.builder()
                        .code("RULE_SHADOWED_BY_MATCH_ALL").severity("WARNING")
                        .fieldPath("priority")
                        .relatedRuleId(existing.getId())
                        .message("被优先级更高的启用 matchAll 规则 #" + existing.getId() + " 遮蔽").build());
            }
        }

        if (isMatchAll) {
            for (DiagnosisPolicy existing : existingRules) {
                if (existingId != null && existingId.equals(existing.getId())) {
                    continue;
                }
                if (existing.isEnabled() && existing.getPriority() > candidatePriority) {
                    issues.add(RuleValidationIssue.builder()
                            .code("RULE_MATCH_ALL_SHADOWS_FOLLOWING").severity("WARNING")
                            .fieldPath("priority")
                            .relatedRuleId(existing.getId())
                            .message("此 matchAll 规则将遮蔽后续启用的规则 #" + existing.getId()).build());
                }
            }
        }

        boolean valid = !hasErrors(issues);
        return RuleValidationResult.builder().valid(valid).issues(issues).build();
    }

    // ---------- Phase 6: 模拟 ----------

    @Override
    public RuleSimulationResult simulate(RuleSimulationRequest request) {
        AssertUtils.notNull(request, "request is null");
        AssertUtils.notNull(request.getRule(), "request.rule is null");
        AssertUtils.notNull(request.getIncident(), "request.incident is null");
        AssertUtils.notNull(request.getTargetPriority(), "request.targetPriority is null");
        if (request.getTargetPriority() <= 0) {
            throw new BusinessException("RULE_INVALID_PRIORITY", "targetPriority must be positive");
        }

        PolicyCreateRequest ruleReq = request.getRule();
        validateForWrite(ruleReq, request.getExistingId());
        IncidentAnalysisDTO incident = request.getIncident();
        int targetPriority = request.getTargetPriority();

        // 规范化候选规则
        PolicyCreateRequest normalized = buildNormalizedForValidation(
                ruleReq,
                RuleNormalizer.normalizeAction(ruleReq.getAction()),
                Boolean.TRUE.equals(ruleReq.getMatchAll())
                        ? LogicOp.AND.getCode()
                        : RuleNormalizer.normalizeLogicOp(ruleReq.getLogicOp()),
                Boolean.TRUE.equals(ruleReq.getMatchAll()));
        DiagnosisPolicy candidatePolicy = PolicyConverter.toPolicy(PolicyType.TRIGGER_RULE, normalized);
        candidatePolicy.setId(null);
        candidatePolicy.setPriority(targetPriority);

        // 构建候选的条件组(matchAll 时为空 AND 组)
        ConditionGroup candidateGroup = candidatePolicy.getConditionGroup();

        // 展平 incident 为 flat-map(与运行时 RuleConditionEvaluator 共享同一份展平逻辑)
        Map<String, String> flatMap = RuleConditionEvaluator.toFlatMap(incident);

        // 逐条件评估候选规则
        List<RuleSimulationResult.ConditionResult> conditionResults = new ArrayList<>();
        List<MatchCondition> candidateConditions = candidateGroup == null
                ? Collections.emptyList()
                : candidateGroup.getConditions();
        if (candidateConditions != null) {
            for (int i = 0; i < candidateConditions.size(); i++) {
                MatchCondition c = candidateConditions.get(i);
                if (c == null) {
                    continue;
                }
                boolean matched = fieldCatalog.matches(flatMap, c);
                conditionResults.add(RuleSimulationResult.ConditionResult.builder()
                        .index(i)
                        .key(c.getKey())
                        .operator(c.getOper())
                        .actualValue(flatMap.get(c.getKey()))
                        .expectedValues(c.getVals())
                        .matched(matched)
                        .build());
            }
        }

        boolean candidateMatched = evaluator.matches(candidateGroup, incident);

        // 构建合并列表:在 targetPriority 位置插入候选
        Long existingId = request.getExistingId();
        List<DiagnosisPolicy> enabledRules = policyService.findEnabledRules().stream()
                .filter(r -> existingId == null || !existingId.equals(r.getId()))
                .collect(Collectors.toList());

        List<DiagnosisPolicy> combined = new ArrayList<>();
        boolean candidateInserted = false;
        for (DiagnosisPolicy rule : enabledRules) {
            if (!candidateInserted && rule.getPriority() > targetPriority) {
                combined.add(candidatePolicy);
                candidateInserted = true;
            }
            combined.add(rule);
        }
        if (!candidateInserted) {
            combined.add(candidatePolicy);
        }

        // 首次命中扫描
        Long finalHitRuleId = null;
        boolean candidateFinalHit = false;
        String finalAction = null;
        for (DiagnosisPolicy rule : combined) {
            boolean matched;
            if (rule == candidatePolicy) {
                matched = candidateMatched;
            } else {
                matched = evaluator.matches(rule.getConditionGroup(), incident);
            }
            if (matched) {
                candidateFinalHit = (rule == candidatePolicy);
                finalHitRuleId = candidateFinalHit ? null : rule.getId();
                finalAction = rule.getAction();
                break;
            }
        }

        boolean shadowed = candidateMatched && !candidateFinalHit;
        Long shadowedByRuleId = shadowed ? finalHitRuleId : null;

        return RuleSimulationResult.builder()
                .candidateMatched(candidateMatched)
                .conditionResults(conditionResults)
                .finalHitRuleId(finalHitRuleId)
                .candidateFinalHit(candidateFinalHit)
                .finalAction(finalAction)
                .shadowed(shadowed)
                .shadowedByRuleId(shadowedByRuleId)
                .build();
    }

    // ---------- Phase 7: 批量启停 ----------

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchToggleEnabled(List<Long> ids, boolean enabled) {
        AssertUtils.isNotEmpty(ids, "ids is empty");

        for (Long id : ids) {
            AssertUtils.notNull(id, "id in ids is null");
        }
        Set<Long> idSet = new HashSet<>(ids);
        if (idSet.size() != ids.size()) {
            throw new BusinessException("RULE_SORT_DUPLICATE_ID", "ids contains duplicates");
        }

        List<DiagnosisRulePO> pos = ruleMapper.selectBatchIds(ids);
        if (pos == null || pos.size() != ids.size()) {
            int found = pos == null ? 0 : pos.size();
            throw new BusinessException("RULE_NOT_FOUND",
                    "some ids not found: expected=" + ids.size() + ", found=" + found);
        }
        for (DiagnosisRulePO po : pos) {
            if (!PolicyType.TRIGGER_RULE.getCode().equals(po.getPolicyType())) {
                throw new BusinessException("RULE_TYPE_MISMATCH",
                        "rule " + po.getId() + " is not a trigger rule");
            }
        }

        int enabledValue = enabled ? 1 : 0;
        for (DiagnosisRulePO po : pos) {
            DiagnosisRulePO update = new DiagnosisRulePO();
            update.setId(po.getId());
            update.setEnabled(enabledValue);
            ruleMapper.updateById(update);
        }

    }

    // ---------- 内部方法 ----------

    /**
     * 按 ID 读取策略并校验为 TRIGGER_RULE 类型,否则抛 BusinessException。
     */
    private DiagnosisPolicy requireTriggerRule(Long id) {
        DiagnosisPolicy existing = policyService.getById(id);
        if (existing == null) {
            throw new BusinessException("RULE_NOT_FOUND", "rule not found: " + id);
        }
        if (existing.getPolicyType() != PolicyType.TRIGGER_RULE) {
            throw new BusinessException("RULE_TYPE_MISMATCH",
                    "rule " + id + " is not a trigger rule");
        }
        return existing;
    }

    /**
     * 校验 matchAll 与 conditions 的一致性。
     */
    private void validateMatchAllConsistency(Boolean matchAll, List<PolicyConditionRequest> conditions) {
        boolean isMatchAll = Boolean.TRUE.equals(matchAll);
        boolean hasConditions = !CollectionUtils.isEmpty(conditions);
        if (isMatchAll && hasConditions) {
            throw new BusinessException("RULE_MATCH_ALL_WITH_CONDITIONS",
                    "matchAll=true requires empty conditions");
        }
        if (!isMatchAll && !hasConditions) {
            throw new BusinessException("RULE_CONDITION_REQUIRED",
                    "matchAll=false requires non-empty conditions");
        }
    }

    /**
     * 规范化后校验:确保没有任何条件的 vals 为 null 或空。
     *
     * <p>{@link RuleNormalizer#normalizeCondition} 会过滤掉 null 值,
     * 若原始 vals 全为 null 则规范化后变为空列表,导致隐式 matchAll。</p>
     */
    private void validateNoEmptyVals(List<PolicyConditionRequest> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            return;
        }
        for (PolicyConditionRequest c : conditions) {
            if (c == null) {
                continue;
            }
            if (c.getVals() == null || c.getVals().isEmpty()) {
                throw new BusinessException("RULE_INVALID_VALUES",
                        "condition vals is empty after normalization (key=" + c.getKey() + ")");
            }
        }
    }

    /**
     * DiagnosisRulePO -> PolicyDetailVO(含 matchAll / conditionSummary / 时间戳)。
     */
    private PolicyDetailVO poToDetailVO(DiagnosisRulePO po) {
        DiagnosisPolicy policy = poToPolicy(po);
        PolicyDetailVO vo = PolicyConverter.toDetailVO(policy);
        vo.setCreatedAt(po.getCreatedAt());
        vo.setUpdatedAt(po.getUpdatedAt());
        vo.setMatchAll(RuleNormalizer.isMatchAll(policy.getConditionGroup()));
        vo.setConditionSummary(RuleNormalizer.buildConditionSummary(policy.getConditionGroup()));
        return vo;
    }

    /**
     * 为分页结果中的每条规则计算静态告警。
     *
     * <p>仅计算确定性告警,不涉及复杂分析:</p>
     * <ul>
     *   <li>启用的 matchAll 规则后还有启用的规则 -> "此全匹配规则将遮挡后续规则"</li>
     *   <li>与其他启用的规则优先级相同 -> "与其他规则优先级相同"</li>
     *   <li>禁用的规则不产生告警</li>
     * </ul>
     */
    private void computeWarnings(List<PolicyDetailVO> records, List<PolicyDetailVO> allRules) {
        for (PolicyDetailVO vo : records) {
            List<String> warnings = new ArrayList<>();
            if (!Boolean.TRUE.equals(vo.getEnabled())) {
                vo.setWarnings(warnings);
                continue;
            }
            if (Boolean.TRUE.equals(vo.getMatchAll())) {
                boolean hasEnabledAfter = allRules.stream()
                        .anyMatch(other -> isDifferentRule(vo, other)
                                && Boolean.TRUE.equals(other.getEnabled())
                                && isAfter(vo, other));
                if (hasEnabledAfter) {
                    warnings.add("此全匹配规则将遮挡后续规则");
                }
            }
            if (vo.getPriority() != null) {
                for (PolicyDetailVO other : allRules) {
                    if (Boolean.TRUE.equals(other.getEnabled())
                            && isDifferentRule(vo, other)
                            && vo.getPriority().equals(other.getPriority())) {
                        warnings.add("与其他规则优先级相同");
                        break;
                    }
                }
            }
            vo.setWarnings(warnings);
        }
    }

    private boolean isDifferentRule(PolicyDetailVO left, PolicyDetailVO right) {
        return left.getId() == null || right.getId() == null || !left.getId().equals(right.getId());
    }

    private boolean isAfter(PolicyDetailVO current, PolicyDetailVO other) {
        int currentPriority = current.getPriority() == null ? 0 : current.getPriority();
        int otherPriority = other.getPriority() == null ? 0 : other.getPriority();
        if (otherPriority != currentPriority) {
            return otherPriority > currentPriority;
        }
        if (current.getId() == null || other.getId() == null) {
            return false;
        }
        return other.getId() > current.getId();
    }

    private List<PolicyDetailVO> toWarningDetails(List<DiagnosisPolicy> policies) {
        if (policies == null || policies.isEmpty()) {
            return Collections.emptyList();
        }
        return policies.stream().map(policy -> {
            PolicyDetailVO vo = PolicyConverter.toDetailVO(policy);
            vo.setMatchAll(RuleNormalizer.isMatchAll(policy.getConditionGroup()));
            return vo;
        }).collect(Collectors.toList());
    }

    private PolicyDetailVO loadRuleDetail(Long id) {
        DiagnosisRulePO po = ruleMapper.selectById(id);
        PolicyDetailVO detail;
        if (po != null) {
            if (!PolicyType.TRIGGER_RULE.getCode().equals(po.getPolicyType())) {
                throw new BusinessException("RULE_TYPE_MISMATCH", "rule " + id + " is not a trigger rule");
            }
            detail = poToDetailVO(po);
        } else {
            DiagnosisPolicy policy = requireTriggerRule(id);
            detail = PolicyConverter.toDetailVO(policy);
            detail.setMatchAll(RuleNormalizer.isMatchAll(policy.getConditionGroup()));
            detail.setConditionSummary(RuleNormalizer.buildConditionSummary(policy.getConditionGroup()));
        }
        List<PolicyDetailVO> warningContext = toWarningDetails(
                policyService.listByType(PolicyType.TRIGGER_RULE));
        computeWarnings(Collections.singletonList(detail),
                warningContext.isEmpty() ? Collections.singletonList(detail) : warningContext);
        return detail;
    }

    private List<PolicyDetailVO> loadRuleDetails(List<DiagnosisPolicy> policies) {
        if (policies == null || policies.isEmpty()) {
            return Collections.emptyList();
        }
        List<PolicyDetailVO> details = new ArrayList<>();
        for (DiagnosisPolicy policy : policies) {
            DiagnosisRulePO po = ruleMapper.selectById(policy.getId());
            PolicyDetailVO detail;
            if (po != null) {
                detail = poToDetailVO(po);
            } else {
                detail = PolicyConverter.toDetailVO(policy);
                detail.setMatchAll(RuleNormalizer.isMatchAll(policy.getConditionGroup()));
                detail.setConditionSummary(RuleNormalizer.buildConditionSummary(policy.getConditionGroup()));
            }
            details.add(detail);
        }
        List<PolicyDetailVO> warningContext = toWarningDetails(policies);
        computeWarnings(details, warningContext.isEmpty() ? details : warningContext);
        return details;
    }

    private String buildCopyName(String sourceName) {
        String baseName = sourceName == null ? "" : sourceName;
        int suffixLength = COPY_NAME_SUFFIX.codePointCount(0, COPY_NAME_SUFFIX.length());
        int maxBaseLength = MAX_RULE_NAME_CODE_POINTS - suffixLength;
        int baseLength = baseName.codePointCount(0, baseName.length());
        if (baseLength > maxBaseLength) {
            int endIndex = baseName.offsetByCodePoints(0, maxBaseLength);
            baseName = baseName.substring(0, endIndex);
        }
        return baseName + COPY_NAME_SUFFIX;
    }

    /**
     * DiagnosisRulePO -> DiagnosisPolicy(解析 conditions JSON)。
     */
    private DiagnosisPolicy poToPolicy(DiagnosisRulePO po) {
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

    /** 解析规则条件；空值为全匹配，非法 JSON 返回 null。 */
    private ConditionGroup parseConditionGroup(Long ruleId, String json) {
        if (json == null || json.trim().isEmpty()) {
            return ConditionGroup.builder()
                    .logicOp(LogicOp.AND)
                    .conditions(Collections.emptyList())
                    .build();
        }
        try {
            String trimmed = json.trim();
            JsonNode root = CONDITION_JSON_MAPPER.readTree(trimmed);
            if (!hasValidConditionsShape(root)) {
                log.error("[rule-mgmt] invalid conditions structure, ruleId={}", ruleId);
                return null;
            }
            if (root.isArray()) {
                String wrapped = "{\"logicOp\":\"AND\",\"conditions\":" + trimmed + "}";
                ConditionGroup group = JsonUtils.toObject(wrapped, ConditionGroup.class);
                return normalizeGroup(ruleId, group);
            }
            ConditionGroup group = JsonUtils.toObject(json, ConditionGroup.class);
            return normalizeGroup(ruleId, group);
        } catch (Exception ex) {
            log.error("[rule-mgmt] invalid conditions JSON, ruleId={}, cause={}",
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

    private ConditionGroup normalizeGroup(Long ruleId, ConditionGroup group) {
        if (group == null || group.getConditions() == null) {
            log.error("[rule-mgmt] invalid conditions structure, ruleId={}", ruleId);
            return null;
        }
        if (group.getLogicOp() == null) {
            group.setLogicOp(LogicOp.AND);
        }
        return group;
    }

    /**
     * {@link ConditionGroup} -> conditions JSON;null 返回 null。
     */
    private String serializeConditionGroup(ConditionGroup group) {
        if (group == null) {
            return null;
        }
        try {
            return JsonUtils.toString(group);
        } catch (Exception ex) {
            log.warn("[rule-mgmt] serialize conditions JSON failed. cause={}", ex.getMessage());
            return null;
        }
    }

    /**
     * 构建校验用的规范化请求副本(不修改原始请求)。
     */
    private PolicyCreateRequest buildNormalizedForValidation(PolicyCreateRequest source,
                                                               String action, String logicOp,
                                                               boolean isMatchAll) {
        PolicyCreateRequest copy = new PolicyCreateRequest();
        copy.setName(source.getName());
        copy.setPriority(source.getPriority());
        copy.setAction(action);
        copy.setDescription(source.getDescription());
        if (isMatchAll) {
            copy.setMatchAll(true);
            copy.setLogicOp(LogicOp.AND.getCode());
            copy.setConditions(Collections.emptyList());
        } else {
            copy.setMatchAll(false);
            copy.setLogicOp(logicOp);
            copy.setConditions(RuleNormalizer.normalizeConditions(source.getConditions()));
        }
        return copy;
    }

    private PolicyCreateRequest toCreateRequest(PolicyUpdateRequest source) {
        PolicyCreateRequest request = new PolicyCreateRequest();
        request.setName(source.getName());
        request.setPriority(source.getPriority());
        request.setLogicOp(source.getLogicOp());
        request.setAction(source.getAction());
        request.setDescription(source.getDescription());
        request.setConditions(source.getConditions());
        request.setMatchAll(source.getMatchAll());
        return request;
    }

    private void validateForWrite(PolicyCreateRequest request, Long existingId) {
        RuleValidationResult result = validateRule(request, existingId);
        if (Boolean.TRUE.equals(result.getValid())) {
            return;
        }
        for (RuleValidationIssue issue : result.getIssues()) {
            if ("ERROR".equals(issue.getSeverity())) {
                throw new BusinessException(issue.getCode(), issue.getMessage());
            }
        }
        throw new BusinessException("RULE_INVALID", "rule validation failed");
    }

    private boolean hasInvalidValues(List<String> values,
                                     RuleFieldCatalog.RuleFieldDescriptor descriptor) {
        if (values == null || values.isEmpty()) {
            return true;
        }
        if (descriptor != null) {
            if (values.size() < descriptor.getMinValues()) {
                return true;
            }
            if (!descriptor.isMultiple() && values.size() != 1) {
                return true;
            }
        }
        for (String value : values) {
            if (value == null || value.trim().isEmpty()) {
                return true;
            }
            if (descriptor != null && descriptor.getValueType() == RuleFieldCatalog.ValueType.NUMBER) {
                try {
                    new BigDecimal(value.trim());
                } catch (NumberFormatException ex) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasErrors(List<RuleValidationIssue> issues) {
        for (RuleValidationIssue issue : issues) {
            if ("ERROR".equals(issue.getSeverity())) {
                return true;
            }
        }
        return false;
    }

    private RuleMetadataVO.Option buildOption(String value, String label) {
        RuleMetadataVO.Option opt = new RuleMetadataVO.Option();
        opt.setValue(value);
        opt.setLabel(label);
        return opt;
    }

}
