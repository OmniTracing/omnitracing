package io.omnitracing.observation.ai.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.omnitracing.common.base.exception.BusinessException;
import io.omnitracing.observation.ai.dto.decision.ConditionGroup;
import io.omnitracing.observation.ai.dto.decision.DiagnosisPolicy;
import io.omnitracing.observation.ai.dto.decision.LogicOp;
import io.omnitracing.observation.ai.dto.decision.MatchCondition;
import io.omnitracing.observation.ai.dto.decision.PolicyConditionRequest;
import io.omnitracing.observation.ai.dto.decision.PolicyCreateRequest;
import io.omnitracing.observation.ai.dto.decision.PolicyDetailVO;
import io.omnitracing.observation.ai.dto.decision.PolicyType;
import io.omnitracing.observation.ai.dto.decision.PolicyUpdateRequest;
import io.omnitracing.observation.ai.dto.decision.RulePageQuery;
import io.omnitracing.observation.ai.dto.decision.RulePageResult;
import io.omnitracing.observation.ai.dto.decision.RuleSimulationRequest;
import io.omnitracing.observation.ai.dto.decision.RuleSimulationResult;
import io.omnitracing.observation.ai.dto.decision.RuleValidationResult;
import io.omnitracing.observation.ai.entity.DiagnosisRulePO;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.mapper.DiagnosisRuleMapper;
import io.omnitracing.observation.ai.service.ConditionEvaluator;
import io.omnitracing.observation.ai.service.DiagnosisPolicyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link DiagnosisRuleManagementServiceImpl} unit tests covering confirmed
 * Critical/High findings from the trigger-rule management review.
 *
 * <p>Uses plain JUnit 5 + Mockito; no Spring context, no real DB/Redis/Kafka/Knot.</p>
 */
class DiagnosisRuleManagementServiceImplTest {

    private DiagnosisPolicyService policyService;
    private DiagnosisRuleMapper ruleMapper;
    private RuleFieldCatalog fieldCatalog;
    private ConditionEvaluator evaluator;
    private DiagnosisRuleManagementServiceImpl service;

    @BeforeEach
    void setUp() {
        policyService = mock(DiagnosisPolicyService.class);
        ruleMapper = mock(DiagnosisRuleMapper.class);
        fieldCatalog = new RuleFieldCatalog();
        evaluator = mock(ConditionEvaluator.class);
        service = new DiagnosisRuleManagementServiceImpl();
        ReflectionTestUtils.setField(service, "policyService", policyService);
        ReflectionTestUtils.setField(service, "ruleMapper", ruleMapper);
        ReflectionTestUtils.setField(service, "fieldCatalog", fieldCatalog);
        ReflectionTestUtils.setField(service, "evaluator", evaluator);
    }

    // ===== Finding A: batchToggleEnabled writes current database rows =====

    @Test
    void batchToggleEnabled_updatesEachCurrentRule() {
        DiagnosisRulePO po1 = rulePO(1L, "TRIGGER_RULE", "rule1", 1, 1);
        DiagnosisRulePO po2 = rulePO(2L, "TRIGGER_RULE", "rule2", 2, 0);
        when(ruleMapper.selectBatchIds(Arrays.asList(1L, 2L)))
                .thenReturn(Arrays.asList(po1, po2));
        when(ruleMapper.updateById(any())).thenReturn(1);

        service.batchToggleEnabled(Arrays.asList(1L, 2L), false);

        ArgumentCaptor<DiagnosisRulePO> captor = ArgumentCaptor.forClass(DiagnosisRulePO.class);
        verify(ruleMapper, times(2)).updateById(captor.capture());
        assertEquals(Arrays.asList(1L, 2L), captor.getAllValues().stream()
                .map(DiagnosisRulePO::getId)
                .collect(java.util.stream.Collectors.toList()));
        assertTrue(captor.getAllValues().stream()
                .allMatch(po -> Integer.valueOf(0).equals(po.getEnabled())));
    }

    // ===== Finding C: shared flattening logic (simulate correctness) =====

    @Test
    void simulate_perConditionResultsMatchRuntimeEvaluatorLogic() {
        // Candidate rule: severity IN [critical]
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("critical"));

        PolicyCreateRequest ruleReq = new PolicyCreateRequest();
        ruleReq.setName("test-rule");
        ruleReq.setPriority(1);
        ruleReq.setLogicOp("AND");
        ruleReq.setAction("proceed");
        ruleReq.setMatchAll(false);
        ruleReq.setConditions(Collections.singletonList(cond));

        IncidentAnalysisDTO incident = new IncidentAnalysisDTO();
        incident.setIncidentId("INC-001");
        incident.setSeverity("critical");

        RuleSimulationRequest request = new RuleSimulationRequest();
        request.setRule(ruleReq);
        request.setTargetPriority(1);
        request.setIncident(incident);

        when(policyService.findEnabledRules()).thenReturn(Collections.emptyList());
        // Mock evaluator to say candidate matches
        when(evaluator.matches(any(ConditionGroup.class), any(IncidentAnalysisDTO.class)))
                .thenReturn(true);

        RuleSimulationResult result = service.simulate(request);

        assertNotNull(result);
        assertTrue(result.getCandidateMatched());
        // Per-condition result: severity should have actualValue = "critical"
        assertNotNull(result.getConditionResults());
        assertEquals(1, result.getConditionResults().size());
        RuleSimulationResult.ConditionResult cr = result.getConditionResults().get(0);
        assertEquals("severity", cr.getKey());
        assertEquals("critical", cr.getActualValue());
        assertTrue(cr.getMatched());
    }

    // ===== Finding D: priority validation (<= 0 invalid) =====

    @Test
    void validateRule_rejectsZeroPriority() {
        PolicyCreateRequest req = validRequest();
        req.setPriority(0);

        RuleValidationResult result = service.validateRule(req, null);

        assertFalse(result.getValid());
        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_PRIORITY".equals(i.getCode())
                        && "ERROR".equals(i.getSeverity())));
    }

    @Test
    void validateRule_rejectsNullPriority() {
        PolicyCreateRequest req = validRequest();
        req.setPriority(null);

        RuleValidationResult result = service.validateRule(req, null);

        assertFalse(result.getValid());
        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_PRIORITY".equals(i.getCode())
                        && "ERROR".equals(i.getSeverity())));
    }

    @Test
    void validateRule_rejectsNegativePriority() {
        PolicyCreateRequest req = validRequest();
        req.setPriority(-1);

        RuleValidationResult result = service.validateRule(req, null);

        assertFalse(result.getValid());
        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_PRIORITY".equals(i.getCode())));
    }

    @Test
    void validateRule_acceptsPositivePriority() {
        PolicyCreateRequest req = validRequest();
        req.setPriority(5);

        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Collections.emptyList());

        RuleValidationResult result = service.validateRule(req, null);

        assertTrue(result.getValid());
    }

    // ===== Finding E: /page reject invalid pageNo/pageSize =====

    @Test
    void pageRules_rejectsPageNoLessThanOne() {
        RulePageQuery query = new RulePageQuery();
        query.setPageNo(0);
        query.setPageSize(20);

        assertThrows(BusinessException.class, () -> service.pageRules(query));
    }

    @Test
    void pageRules_rejectsPageSizeLessThanOne() {
        RulePageQuery query = new RulePageQuery();
        query.setPageNo(1);
        query.setPageSize(0);

        assertThrows(BusinessException.class, () -> service.pageRules(query));
    }

    @Test
    void pageRules_rejectsPageSizeGreaterThanHundred() {
        RulePageQuery query = new RulePageQuery();
        query.setPageNo(1);
        query.setPageSize(101);

        assertThrows(BusinessException.class, () -> service.pageRules(query));
    }

    @Test
    void pageRules_acceptsValidBounds() {
        RulePageQuery query = new RulePageQuery();
        query.setPageNo(1);
        query.setPageSize(50);

        Page<DiagnosisRulePO> mockPage = new Page<>(1, 50);
        mockPage.setRecords(Collections.emptyList());
        mockPage.setTotal(0);
        when(ruleMapper.selectPage(any(), any())).thenReturn(mockPage);

        RulePageResult<PolicyDetailVO> result = service.pageRules(query);
        assertNotNull(result);
    }

    // ===== Finding F: stable validation issue codes =====

    @Test
    void validateRule_blankNameProducesRuleInvalidName() {
        PolicyCreateRequest req = validRequest();
        req.setName("  ");

        RuleValidationResult result = service.validateRule(req, null);

        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_NAME".equals(i.getCode())));
    }

    @Test
    void validateRule_invalidActionProducesRuleInvalidAction() {
        PolicyCreateRequest req = validRequest();
        req.setAction("invalid-action");

        RuleValidationResult result = service.validateRule(req, null);

        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_ACTION".equals(i.getCode())));
    }

    @Test
    void validateRule_invalidLogicOpProducesRuleInvalidLogicOp() {
        PolicyCreateRequest req = validRequest();
        req.setLogicOp("XOR");

        RuleValidationResult result = service.validateRule(req, null);

        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_LOGIC_OP".equals(i.getCode())));
    }

    @Test
    void validateRule_missingConditionsProducesRuleConditionRequired() {
        PolicyCreateRequest req = validRequest();
        req.setMatchAll(false);
        req.setConditions(null);

        RuleValidationResult result = service.validateRule(req, null);

        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_CONDITION_REQUIRED".equals(i.getCode())));
    }

    @Test
    void validateRule_matchAllWithConditionsProducesRuleMatchAllWithConditions() {
        PolicyCreateRequest req = validRequest();
        req.setMatchAll(true);
        // conditions already set in validRequest()

        RuleValidationResult result = service.validateRule(req, null);

        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_MATCH_ALL_WITH_CONDITIONS".equals(i.getCode())));
    }

    @Test
    void validateRule_unsupportedFieldProducesRuleInvalidField() {
        PolicyCreateRequest req = validRequest();
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("nonExistentField");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("val"));
        req.setConditions(Collections.singletonList(cond));

        RuleValidationResult result = service.validateRule(req, null);

        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_FIELD".equals(i.getCode())));
    }

    @Test
    void validateRule_rejectsLabelsWildcardPlaceholder() {
        PolicyCreateRequest req = validRequest();
        req.getConditions().get(0).setKey("labels.*");

        RuleValidationResult result = service.validateRule(req, null);

        assertFalse(result.getValid());
        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_FIELD".equals(i.getCode())));
    }

    @Test
    void validateRule_unsupportedOperatorProducesRuleInvalidOperator() {
        PolicyCreateRequest req = validRequest();
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("CONTAINS"); // not in common MatchConditionOperEnum
        cond.setVals(Collections.singletonList("val"));
        req.setConditions(Collections.singletonList(cond));

        RuleValidationResult result = service.validateRule(req, null);

        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_OPERATOR".equals(i.getCode())));
    }

    @Test
    void validateRule_emptyValuesProducesRuleInvalidValues() {
        PolicyCreateRequest req = validRequest();
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.emptyList()); // empty values
        req.setConditions(Collections.singletonList(cond));

        RuleValidationResult result = service.validateRule(req, null);

        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_VALUES".equals(i.getCode())));
    }

    @Test
    void validateRule_nullActionProducesRuleInvalidAction() {
        PolicyCreateRequest req = validRequest();
        req.setAction(null);

        RuleValidationResult result = service.validateRule(req, null);

        assertFalse(result.getValid());
        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_ACTION".equals(i.getCode())));
    }

    @Test
    void validateRule_nullLogicOpProducesRuleInvalidLogicOp() {
        PolicyCreateRequest req = validRequest();
        req.setLogicOp(null);

        RuleValidationResult result = service.validateRule(req, null);

        assertFalse(result.getValid());
        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_LOGIC_OP".equals(i.getCode())));
    }

    @Test
    void validateRule_blankValueProducesRuleInvalidValues() {
        PolicyCreateRequest req = validRequest();
        req.getConditions().get(0).setVals(Collections.singletonList("  "));

        RuleValidationResult result = service.validateRule(req, null);

        assertFalse(result.getValid());
        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_VALUES".equals(i.getCode())));
    }

    @Test
    void validateRule_nonNumericValueForNumberFieldProducesRuleInvalidValues() {
        PolicyCreateRequest req = validRequest();
        PolicyConditionRequest condition = req.getConditions().get(0);
        condition.setKey("eventTime");
        condition.setOper("GREATER_THAN");
        condition.setVals(Collections.singletonList("tomorrow"));

        RuleValidationResult result = service.validateRule(req, null);

        assertFalse(result.getValid());
        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_VALUES".equals(i.getCode())));
    }

    @Test
    void validateRule_conflictCodesPresent() {
        // Two rules with same conditions but different actions -> RULE_ACTION_CONFLICT
        DiagnosisPolicy existing = DiagnosisPolicy.builder()
                .id(10L)
                .policyType(PolicyType.TRIGGER_RULE)
                .name("existing")
                .enabled(true)
                .priority(5)
                .action("skip")
                .conditionGroup(ConditionGroup.builder()
                        .logicOp(LogicOp.AND)
                        .conditions(Collections.singletonList(
                                MatchCondition.builder()
                                        .key("severity")
                                        .oper("IN")
                                        .vals(Collections.singletonList("critical"))
                                        .build()))
                        .build())
                .build();

        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Collections.singletonList(existing));

        PolicyCreateRequest req = validRequest();
        req.setPriority(5);
        req.setAction("proceed"); // opposite action

        RuleValidationResult result = service.validateRule(req, null);

        assertTrue(result.getIssues().stream()
                .anyMatch(i -> "RULE_ACTION_CONFLICT".equals(i.getCode())));
        assertTrue(result.getIssues().stream()
                .allMatch(i -> i.getFieldPath() != null && !i.getFieldPath().trim().isEmpty()),
                "every validation issue must identify a stable field path");
    }

    // ===== Finding G: sort failure stable codes =====

    @Test
    void sortRules_emptyThrowsRuleSortEmpty() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.sortRules(Collections.emptyList()));
        assertEquals("RULE_SORT_EMPTY", ex.getCode());
    }

    @Test
    void sortRules_duplicateIdThrowsRuleSortDuplicateId() {
        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Arrays.asList(
                        policy(1L, "rule1", 1),
                        policy(2L, "rule2", 2)));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.sortRules(Arrays.asList(1L, 1L)));
        assertEquals("RULE_SORT_DUPLICATE_ID", ex.getCode());
    }

    @Test
    void sortRules_setMismatchThrowsRuleSortSetMismatch() {
        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Arrays.asList(
                        policy(1L, "rule1", 1),
                        policy(2L, "rule2", 2)));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.sortRules(Collections.singletonList(1L)));
        assertEquals("RULE_SORT_SET_MISMATCH", ex.getCode());
    }

    @Test
    void sortRules_nonTriggerIdThrowsSetMismatch() {
        DiagnosisPolicy triggerRule = policy(1L, "rule1", 1);

        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Collections.singletonList(triggerRule));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.sortRules(Arrays.asList(1L, 99L)));
        assertEquals("RULE_SORT_SET_MISMATCH", ex.getCode());
    }

    @Test
    void sortRules_validSetReturnsSortedDetailList() {
        DiagnosisPolicy r1 = policy(1L, "rule1", 1);
        DiagnosisPolicy r2 = policy(2L, "rule2", 2);

        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Arrays.asList(r1, r2));

        List<PolicyDetailVO> result = service.sortRules(Arrays.asList(2L, 1L));

        assertNotNull(result);
        assertEquals(2, result.size());
        verify(policyService).updatePriority(Arrays.asList(2L, 1L));
    }

    @Test
    void requireTriggerRule_unknownPolicyTypeThrowsRuleTypeMismatch() {
        DiagnosisPolicy unknown = DiagnosisPolicy.builder()
                .id(99L)
                .policyType(null)
                .name("legacy-policy")
                .enabled(true)
                .priority(1)
                .action("proceed")
                .conditionGroup(ConditionGroup.builder()
                        .logicOp(LogicOp.AND)
                        .conditions(Collections.emptyList())
                        .build())
                .build();
        when(policyService.getById(99L)).thenReturn(unknown);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.toggleEnabled(99L, true));
        assertEquals("RULE_TYPE_MISMATCH", ex.getCode());
    }

    @Test
    void batchToggleEnabled_unknownPolicyTypeThrowsRuleTypeMismatch() {
        DiagnosisRulePO po = rulePO(99L, "LEGACY_POLICY", "legacy-policy", 1, 1);
        when(ruleMapper.selectBatchIds(Collections.singletonList(99L)))
                .thenReturn(Collections.singletonList(po));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.batchToggleEnabled(Collections.singletonList(99L), true));
        assertEquals("RULE_TYPE_MISMATCH", ex.getCode());
    }

    // ===== Finding H: copyRule insert after source + renormalize =====

    @Test
    void copyRule_insertsAfterSourceAndRenormalizesPriorities() {
        // Source rule is id=2, priority=2
        // Rules: A(id=1,pri=1), B(id=2,pri=2), C(id=3,pri=3)
        DiagnosisPolicy source = policy(2L, "ruleB", 2);
        DiagnosisPolicy ruleA = policy(1L, "ruleA", 1);
        DiagnosisPolicy ruleC = policy(3L, "ruleC", 3);
        DiagnosisPolicy copyPolicy = DiagnosisPolicy.builder()
                .id(4L)
                .policyType(PolicyType.TRIGGER_RULE)
                .name("ruleB-副本")
                .enabled(false)
                .priority(3)
                .action("proceed")
                .conditionGroup(ConditionGroup.builder()
                        .logicOp(LogicOp.AND)
                        .conditions(Collections.singletonList(
                                MatchCondition.builder()
                                        .key("severity")
                                        .oper("IN")
                                        .vals(Collections.singletonList("critical"))
                                        .build()))
                        .build())
                .build();

        when(policyService.getById(2L)).thenReturn(source);
        when(policyService.getById(4L)).thenReturn(copyPolicy);
        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Arrays.asList(ruleA, source, ruleC));

        // Simulate auto-increment ID for the insert
        when(ruleMapper.insert(any())).thenAnswer(invocation -> {
            DiagnosisRulePO po = invocation.getArgument(0);
            po.setId(4L);
            return 1;
        });

        PolicyDetailVO vo = service.copyRule(2L);

        assertNotNull(vo);
        assertEquals(4L, vo.getId());

        // Verify the copy was inserted with enabled=0 (disabled) and name + "-副本"
        ArgumentCaptor<DiagnosisRulePO> poCaptor = ArgumentCaptor.forClass(DiagnosisRulePO.class);
        verify(ruleMapper).insert(poCaptor.capture());
        DiagnosisRulePO insertedPO = poCaptor.getValue();
        assertEquals(0, insertedPO.getEnabled().intValue(), "copy must be disabled");
        assertEquals("ruleB-副本", insertedPO.getName());
        assertEquals("proceed", insertedPO.getAction());

        // Verify updatePriority was called with copy inserted right after source:
        // [1, 2, 4(copy), 3] -> priorities 1,2,3,4
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Long>> orderCaptor = ArgumentCaptor.forClass(List.class);
        verify(policyService).updatePriority(orderCaptor.capture());
        List<Long> order = orderCaptor.getValue();
        assertEquals(Arrays.asList(1L, 2L, 4L, 3L), order,
                "copy must be immediately after source, followed by remaining rules");
    }

    @Test
    void copyRule_copyIsDisabled() {
        DiagnosisPolicy source = policy(2L, "ruleB", 2);
        DiagnosisPolicy copyPolicy = DiagnosisPolicy.builder()
                .id(10L)
                .policyType(PolicyType.TRIGGER_RULE)
                .name("ruleB-副本")
                .enabled(false)
                .priority(1)
                .action("proceed")
                .conditionGroup(ConditionGroup.builder()
                        .logicOp(LogicOp.AND)
                        .conditions(Collections.emptyList())
                        .build())
                .build();
        when(policyService.getById(2L)).thenReturn(source);
        when(policyService.getById(10L)).thenReturn(copyPolicy);
        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Collections.singletonList(source));
        when(ruleMapper.insert(any())).thenAnswer(invocation -> {
            DiagnosisRulePO po = invocation.getArgument(0);
            po.setId(10L);
            return 1;
        });

        PolicyDetailVO vo = service.copyRule(2L);

        ArgumentCaptor<DiagnosisRulePO> poCaptor = ArgumentCaptor.forClass(DiagnosisRulePO.class);
        verify(ruleMapper).insert(poCaptor.capture());
        assertEquals(0, poCaptor.getValue().getEnabled().intValue());
    }

    @Test
    void copyRule_truncatesLongNameBeforeAddingCopySuffix() {
        String longName = String.join("", Collections.nCopies(128, "规"));
        DiagnosisPolicy source = policy(2L, longName, 2);
        DiagnosisPolicy copyPolicy = policy(10L,
                String.join("", Collections.nCopies(125, "规")) + "-副本", 3);
        copyPolicy.setEnabled(false);

        when(policyService.getById(2L)).thenReturn(source);
        when(policyService.getById(10L)).thenReturn(copyPolicy);
        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Collections.singletonList(source));
        when(ruleMapper.insert(any())).thenAnswer(invocation -> {
            DiagnosisRulePO po = invocation.getArgument(0);
            po.setId(10L);
            return 1;
        });

        service.copyRule(2L);

        ArgumentCaptor<DiagnosisRulePO> captor = ArgumentCaptor.forClass(DiagnosisRulePO.class);
        verify(ruleMapper).insert(captor.capture());
        String copyName = captor.getValue().getName();
        assertTrue(copyName.endsWith("-副本"));
        assertTrue(copyName.codePointCount(0, copyName.length()) <= 128);
    }

    @Test
    void copyRule_listByTypeIncludesCopy_noDuplicateIdInOrder() {
        // Realistic scenario: after ruleMapper.insert assigns copyId=4,
        // policyService.listByType(TRIGGER_RULE) returns the copy too.
        // Rules: A(id=1,pri=1), B(id=2,pri=2), copy(id=4,pri=2), C(id=3,pri=3)
        DiagnosisPolicy source = policy(2L, "ruleB", 2);
        DiagnosisPolicy ruleA = policy(1L, "ruleA", 1);
        DiagnosisPolicy ruleC = policy(3L, "ruleC", 3);
        DiagnosisPolicy copyRule = policy(4L, "ruleB-副本", 2);

        DiagnosisPolicy copyPolicy = DiagnosisPolicy.builder()
                .id(4L)
                .policyType(PolicyType.TRIGGER_RULE)
                .name("ruleB-副本")
                .enabled(false)
                .priority(3)
                .action("proceed")
                .conditionGroup(ConditionGroup.builder()
                        .logicOp(LogicOp.AND)
                        .conditions(Collections.singletonList(
                                MatchCondition.builder()
                                        .key("severity")
                                        .oper("IN")
                                        .vals(Collections.singletonList("critical"))
                                        .build()))
                        .build())
                .build();

        when(policyService.getById(2L)).thenReturn(source);
        when(policyService.getById(4L)).thenReturn(copyPolicy);
        // listByType returns rules INCLUDING the newly inserted copy
        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Arrays.asList(ruleA, source, copyRule, ruleC));

        when(ruleMapper.insert(any())).thenAnswer(invocation -> {
            DiagnosisRulePO po = invocation.getArgument(0);
            po.setId(4L);
            return 1;
        });

        service.copyRule(2L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Long>> orderCaptor = ArgumentCaptor.forClass(List.class);
        verify(policyService).updatePriority(orderCaptor.capture());
        List<Long> order = orderCaptor.getValue();

        // Copy must appear exactly once, immediately after source: [1, 2, 4, 3]
        assertEquals(Arrays.asList(1L, 2L, 4L, 3L), order,
                "copy must appear exactly once after source, no duplicates");
        // No duplicate IDs
        assertEquals(new HashSet<>(order).size(), order.size(),
                "ordered IDs must be unique");
    }

    // ===== C1: createRule rejects empty vals after normalization =====

    @Test
    void createRule_rejectsConditionWithEmptyValsAfterNormalization() {
        PolicyCreateRequest req = validRequest();
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        // vals=[null] -> normalizeCondition filters null -> vals=[] -> implicit matchAll
        cond.setVals(Arrays.asList((String) null));
        req.setConditions(Collections.singletonList(cond));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.createRule(req));
        assertEquals("RULE_INVALID_VALUES", ex.getCode());
    }

    @Test
    void createRule_rejectsUnsupportedFieldInServiceLayer() {
        PolicyCreateRequest req = validRequest();
        req.getConditions().get(0).setKey("unknownField");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.createRule(req));

        assertEquals("RULE_INVALID_FIELD", ex.getCode());
        verify(policyService, never()).create(any());
    }

    @Test
    void updateRule_rejectsConditionWithEmptyValsAfterNormalization() {
        PolicyUpdateRequest req = new PolicyUpdateRequest();
        req.setName("test-rule");
        req.setPriority(5);
        req.setLogicOp("AND");
        req.setAction("proceed");
        req.setMatchAll(false);
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Arrays.asList((String) null));
        req.setConditions(Collections.singletonList(cond));

        DiagnosisPolicy existing = policy(1L, "existing", 5);
        when(policyService.getById(1L)).thenReturn(existing);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.updateRule(1L, req));
        assertEquals("RULE_INVALID_VALUES", ex.getCode());
    }

    @Test
    void updateRule_blankNameUsesStableValidationCode() {
        PolicyUpdateRequest req = new PolicyUpdateRequest();
        req.setName("  ");
        req.setPriority(5);
        req.setLogicOp("AND");
        req.setAction("proceed");
        req.setMatchAll(false);
        req.setConditions(validRequest().getConditions());

        when(policyService.getById(1L)).thenReturn(policy(1L, "existing", 5));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.updateRule(1L, req));

        assertEquals("RULE_INVALID_NAME", ex.getCode());
    }

    // ===== I3: simulation consistency with runtime order =====

    @Test
    void simulate_withExistingId_excludesOldVersion() {
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("critical"));

        PolicyCreateRequest ruleReq = new PolicyCreateRequest();
        ruleReq.setName("test-rule");
        ruleReq.setPriority(5);
        ruleReq.setLogicOp("AND");
        ruleReq.setAction("proceed");
        ruleReq.setMatchAll(false);
        ruleReq.setConditions(Collections.singletonList(cond));

        IncidentAnalysisDTO incident = new IncidentAnalysisDTO();
        incident.setIncidentId("INC-001");
        incident.setSeverity("critical");

        // Existing rule with id=10 at same priority
        DiagnosisPolicy existingRule = policy(10L, "existing", 5);

        RuleSimulationRequest request = new RuleSimulationRequest();
        request.setRule(ruleReq);
        request.setTargetPriority(5);
        request.setIncident(incident);
        request.setExistingId(10L);

        when(policyService.findEnabledRules()).thenReturn(Collections.singletonList(existingRule));
        when(evaluator.matches(any(ConditionGroup.class), any(IncidentAnalysisDTO.class)))
                .thenReturn(true);

        RuleSimulationResult result = service.simulate(request);

        assertNotNull(result);
        // Existing rule with id=10 is excluded, so candidate should be the final hit
        assertTrue(result.getCandidateMatched());
        assertTrue(result.getCandidateFinalHit());
        assertFalse(result.getShadowed());
    }

    @Test
    void simulate_candidateGoesAfterSamePriorityRules() {
        // Two existing rules at priority 5
        DiagnosisPolicy rule1 = policy(1L, "rule1", 5);
        DiagnosisPolicy rule2 = policy(2L, "rule2", 5);

        // Candidate at priority 5
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("critical"));

        PolicyCreateRequest ruleReq = new PolicyCreateRequest();
        ruleReq.setName("test-rule");
        ruleReq.setPriority(5);
        ruleReq.setLogicOp("AND");
        ruleReq.setAction("proceed");
        ruleReq.setMatchAll(false);
        ruleReq.setConditions(Collections.singletonList(cond));

        IncidentAnalysisDTO incident = new IncidentAnalysisDTO();
        incident.setIncidentId("INC-001");
        incident.setSeverity("critical");

        RuleSimulationRequest request = new RuleSimulationRequest();
        request.setRule(ruleReq);
        request.setTargetPriority(5);
        request.setIncident(incident);

        // All rules match; candidate should go AFTER same-priority rules
        when(policyService.findEnabledRules()).thenReturn(Arrays.asList(rule1, rule2));
        when(evaluator.matches(any(ConditionGroup.class), any(IncidentAnalysisDTO.class)))
                .thenReturn(true);

        RuleSimulationResult result = service.simulate(request);

        assertNotNull(result);
        // Since candidate goes AFTER same-priority rules, rule1 (first) should win
        assertTrue(result.getCandidateMatched());
        assertFalse(result.getCandidateFinalHit());
        assertTrue(result.getShadowed());
        assertEquals(1L, result.getFinalHitRuleId());
    }

    @Test
    void simulate_rejectsInvalidCandidateRule() {
        PolicyCreateRequest ruleReq = validRequest();
        ruleReq.setAction(null);

        RuleSimulationRequest request = new RuleSimulationRequest();
        request.setRule(ruleReq);
        request.setTargetPriority(1);
        request.setIncident(new IncidentAnalysisDTO());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.simulate(request));

        assertEquals("RULE_INVALID_ACTION", ex.getCode());
    }

    @Test
    void simulate_rejectsNonPositiveTargetPriority() {
        RuleSimulationRequest request = new RuleSimulationRequest();
        request.setRule(validRequest());
        request.setTargetPriority(0);
        request.setIncident(new IncidentAnalysisDTO());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.simulate(request));

        assertEquals("RULE_INVALID_PRIORITY", ex.getCode());
    }

    // ===== I5: pageRules includes warnings for matchAll rule =====

    @Test
    void pageRules_includesWarningsForMatchAllRule() {
        // matchAll rule: enabled, priority 1, empty conditions
        DiagnosisRulePO matchAllPO = new DiagnosisRulePO();
        matchAllPO.setId(1L);
        matchAllPO.setPolicyType("TRIGGER_RULE");
        matchAllPO.setName("matchAll-rule");
        matchAllPO.setPriority(1);
        matchAllPO.setEnabled(1);
        matchAllPO.setAction("proceed");
        matchAllPO.setConditions(""); // empty -> matchAll

        // Another enabled rule after it
        DiagnosisRulePO otherPO = new DiagnosisRulePO();
        otherPO.setId(2L);
        otherPO.setPolicyType("TRIGGER_RULE");
        otherPO.setName("other-rule");
        otherPO.setPriority(2);
        otherPO.setEnabled(1);
        otherPO.setAction("proceed");
        otherPO.setConditions("[{\"key\":\"severity\",\"oper\":\"IN\",\"vals\":[\"critical\"]}]");

        Page<DiagnosisRulePO> mockPage = new Page<>(1, 20);
        mockPage.setRecords(Arrays.asList(matchAllPO, otherPO));
        mockPage.setTotal(2L);
        when(ruleMapper.selectPage(any(), any())).thenReturn(mockPage);

        RulePageQuery query = new RulePageQuery();
        query.setPageNo(1);
        query.setPageSize(20);

        RulePageResult<PolicyDetailVO> result = service.pageRules(query);

        assertNotNull(result);
        assertEquals(2, result.getRecords().size());
        PolicyDetailVO matchAllVO = result.getRecords().get(0);
        assertTrue(matchAllVO.getMatchAll());
        assertNotNull(matchAllVO.getWarnings());
        assertTrue(matchAllVO.getWarnings().stream()
                .anyMatch(w -> w.contains("遮挡")),
                "matchAll rule should have shadowing warning");
    }

    @Test
    void pageRules_disabledRuleHasNoWarnings() {
        DiagnosisRulePO disabledPO = new DiagnosisRulePO();
        disabledPO.setId(1L);
        disabledPO.setPolicyType("TRIGGER_RULE");
        disabledPO.setName("disabled-rule");
        disabledPO.setPriority(1);
        disabledPO.setEnabled(0); // disabled
        disabledPO.setAction("proceed");
        disabledPO.setConditions("");

        Page<DiagnosisRulePO> mockPage = new Page<>(1, 20);
        mockPage.setRecords(Collections.singletonList(disabledPO));
        mockPage.setTotal(1L);
        when(ruleMapper.selectPage(any(), any())).thenReturn(mockPage);

        RulePageQuery query = new RulePageQuery();
        query.setPageNo(1);
        query.setPageSize(20);

        RulePageResult<PolicyDetailVO> result = service.pageRules(query);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
        PolicyDetailVO vo = result.getRecords().get(0);
        assertNotNull(vo.getWarnings());
        assertTrue(vo.getWarnings().isEmpty(), "disabled rule should have no warnings");
    }

    @Test
    void pageRules_matchAllWarningUsesRulesOutsideCurrentPage() {
        DiagnosisRulePO matchAllPO = rulePO(1L, "TRIGGER_RULE", "match-all", 1, 1);
        matchAllPO.setConditions("");

        Page<DiagnosisRulePO> mockPage = new Page<>(1, 1);
        mockPage.setRecords(Collections.singletonList(matchAllPO));
        mockPage.setTotal(2L);
        when(ruleMapper.selectPage(any(), any())).thenReturn(mockPage);

        DiagnosisPolicy matchAll = DiagnosisPolicy.builder()
                .id(1L).policyType(PolicyType.TRIGGER_RULE).name("match-all")
                .enabled(true).priority(1).action("proceed")
                .conditionGroup(ConditionGroup.builder()
                        .logicOp(LogicOp.AND).conditions(Collections.emptyList()).build())
                .build();
        DiagnosisPolicy following = policy(2L, "following", 2);
        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Arrays.asList(matchAll, following));

        RulePageQuery query = new RulePageQuery();
        query.setPageNo(1);
        query.setPageSize(1);

        RulePageResult<PolicyDetailVO> result = service.pageRules(query);

        assertTrue(result.getRecords().get(0).getWarnings().stream()
                .anyMatch(w -> w.contains("遮挡")));
    }

    @Test
    void sortRules_returnsCompletePersistedDetails() {
        DiagnosisPolicy matchAll = DiagnosisPolicy.builder()
                .id(1L).policyType(PolicyType.TRIGGER_RULE).name("match-all")
                .enabled(true).priority(1).action("proceed")
                .conditionGroup(ConditionGroup.builder()
                        .logicOp(LogicOp.AND).conditions(Collections.emptyList()).build())
                .build();
        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Collections.singletonList(matchAll));

        DiagnosisRulePO persisted = rulePO(1L, "TRIGGER_RULE", "match-all", 1, 1);
        persisted.setConditions("");
        Date updatedAt = new Date(3000L);
        persisted.setUpdatedAt(updatedAt);
        when(ruleMapper.selectById(1L)).thenReturn(persisted);

        List<PolicyDetailVO> result = service.sortRules(Collections.singletonList(1L));

        assertEquals(1, result.size());
        assertTrue(result.get(0).getMatchAll());
        assertEquals("匹配全部", result.get(0).getConditionSummary());
        assertEquals(updatedAt, result.get(0).getUpdatedAt());
        assertNotNull(result.get(0).getWarnings());
    }

    @Test
    void updateRule_returnsCompleteDetailFromPersistedRecord() {
        PolicyUpdateRequest request = new PolicyUpdateRequest();
        request.setName("updated");
        request.setPriority(5);
        request.setLogicOp("AND");
        request.setAction("proceed");
        request.setMatchAll(true);
        request.setConditions(Collections.emptyList());

        when(policyService.getById(1L)).thenReturn(policy(1L, "existing", 5));
        DiagnosisRulePO persisted = rulePO(1L, "TRIGGER_RULE", "updated", 5, 1);
        persisted.setConditions("");
        Date createdAt = new Date(1000L);
        Date updatedAt = new Date(2000L);
        persisted.setCreatedAt(createdAt);
        persisted.setUpdatedAt(updatedAt);
        when(ruleMapper.selectById(1L)).thenReturn(persisted);
        when(policyService.listByType(PolicyType.TRIGGER_RULE))
                .thenReturn(Collections.singletonList(DiagnosisPolicy.builder()
                        .id(1L).policyType(PolicyType.TRIGGER_RULE).name("updated")
                        .enabled(true).priority(5).action("proceed")
                        .conditionGroup(ConditionGroup.builder()
                                .logicOp(LogicOp.AND).conditions(Collections.emptyList()).build())
                        .build()));

        PolicyDetailVO result = service.updateRule(1L, request);

        assertTrue(result.getMatchAll());
        assertEquals("匹配全部", result.getConditionSummary());
        assertEquals(createdAt, result.getCreatedAt());
        assertEquals(updatedAt, result.getUpdatedAt());
        assertNotNull(result.getWarnings());
    }

    // ===== Helper methods =====

    private PolicyCreateRequest validRequest() {
        PolicyCreateRequest req = new PolicyCreateRequest();
        req.setName("test-rule");
        req.setPriority(5);
        req.setLogicOp("AND");
        req.setAction("proceed");
        req.setMatchAll(false);
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("critical"));
        req.setConditions(Collections.singletonList(cond));
        return req;
    }

    private DiagnosisPolicy policy(Long id, String name, int priority) {
        return DiagnosisPolicy.builder()
                .id(id)
                .policyType(PolicyType.TRIGGER_RULE)
                .name(name)
                .enabled(true)
                .priority(priority)
                .action("proceed")
                .conditionGroup(ConditionGroup.builder()
                        .logicOp(LogicOp.AND)
                        .conditions(Collections.singletonList(
                                MatchCondition.builder()
                                        .key("severity")
                                        .oper("IN")
                                        .vals(Collections.singletonList("critical"))
                                        .build()))
                        .build())
                .build();
    }

    private DiagnosisRulePO rulePO(Long id, String policyType, String name,
                                    int priority, int enabled) {
        DiagnosisRulePO po = new DiagnosisRulePO();
        po.setId(id);
        po.setPolicyType(policyType);
        po.setName(name);
        po.setPriority(priority);
        po.setEnabled(enabled);
        po.setAction("proceed");
        po.setConditions("[{\"key\":\"severity\",\"oper\":\"IN\",\"vals\":[\"critical\"]}]");
        return po;
    }
}
