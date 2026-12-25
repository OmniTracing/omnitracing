package io.omnitracing.observation.ai.controller;

import io.omnitracing.common.base.exception.BusinessException;
import io.omnitracing.common.base.response.BaseResponse;
import io.omnitracing.observation.ai.config.GlobalExceptionHandler;
import io.omnitracing.observation.ai.dto.decision.*;
import io.omnitracing.observation.ai.service.DiagnosisDryRunService;
import io.omnitracing.observation.ai.service.DiagnosisPolicyService;
import io.omnitracing.observation.ai.service.DiagnosisRuleManagementService;
import io.omnitracing.observation.ai.service.impl.RuleFieldCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link DiagnosisRuleController} unit tests covering confirmed findings
 * B (sort returns list), D (priority validation), E (page bounds), I (name+priority validation).
 */
class DiagnosisRuleControllerTest {

    private DiagnosisPolicyService policyService;
    private DiagnosisRuleManagementService managementService;
    private RuleFieldCatalog fieldCatalog;
    private DiagnosisDryRunService dryRunService;
    private DiagnosisRuleController controller;

    @BeforeEach
    void setUp() {
        policyService = mock(DiagnosisPolicyService.class);
        managementService = mock(DiagnosisRuleManagementService.class);
        fieldCatalog = new RuleFieldCatalog();
        dryRunService = mock(DiagnosisDryRunService.class);
        controller = new DiagnosisRuleController(
                policyService, managementService, fieldCatalog, dryRunService);
    }

    // ===== Finding B: sort() returns sorted list =====

    @Test
    void sort_returnsSortedRuleListNotBoolean() {
        PolicySortRequest request = new PolicySortRequest();
        request.setIds(Arrays.asList(1L, 2L));

        PolicyDetailVO vo1 = new PolicyDetailVO();
        vo1.setId(1L);
        vo1.setName("rule1");
        PolicyDetailVO vo2 = new PolicyDetailVO();
        vo2.setId(2L);
        vo2.setName("rule2");

        when(managementService.sortRules(Arrays.asList(1L, 2L)))
                .thenReturn(Arrays.asList(vo1, vo2));

        ResponseEntity<BaseResponse<List<PolicyDetailVO>>> response =
                controller.sort(request);

        assertNotNull(response);
        assertNotNull(response.getBody());
        assertNotNull(response.getBody().getData());
        assertEquals(2, response.getBody().getData().size());
        assertEquals(1L, response.getBody().getData().get(0).getId());
        assertEquals(2L, response.getBody().getData().get(1).getId());
    }

    @Test
    void sort_emptyIdsReturnsError() {
        PolicySortRequest request = new PolicySortRequest();
        request.setIds(Collections.emptyList());

        ResponseEntity<BaseResponse<List<PolicyDetailVO>>> response =
                controller.sort(request);

        assertNotNull(response.getBody());
        assertNull(response.getBody().getData());
        assertNotNull(response.getBody().getCode());
    }

    // ===== Finding D + I: create/update validation =====

    @Test
    void create_rejectsBlankName() {
        PolicyCreateRequest request = new PolicyCreateRequest();
        request.setName("  ");
        request.setPriority(5);
        request.setLogicOp("AND");
        request.setAction("proceed");
        request.setMatchAll(false);
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("critical"));
        request.setConditions(Collections.singletonList(cond));

        ResponseEntity<BaseResponse<Long>> response = controller.create(request);

        assertNotNull(response.getBody());
        assertNull(response.getBody().getData());
        assertNotNull(response.getBody().getCode());
    }

    @Test
    void create_rejectsNonPositivePriority() {
        PolicyCreateRequest request = new PolicyCreateRequest();
        request.setName("test-rule");
        request.setPriority(0);
        request.setLogicOp("AND");
        request.setAction("proceed");
        request.setMatchAll(false);
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("critical"));
        request.setConditions(Collections.singletonList(cond));

        ResponseEntity<BaseResponse<Long>> response = controller.create(request);

        assertNotNull(response.getBody());
        assertNull(response.getBody().getData());
        assertNotNull(response.getBody().getCode());
    }

    @Test
    void create_rejectsNegativePriority() {
        PolicyCreateRequest request = new PolicyCreateRequest();
        request.setName("test-rule");
        request.setPriority(-1);
        request.setLogicOp("AND");
        request.setAction("proceed");
        request.setMatchAll(false);
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("critical"));
        request.setConditions(Collections.singletonList(cond));

        ResponseEntity<BaseResponse<Long>> response = controller.create(request);

        assertNotNull(response.getBody());
        assertNull(response.getBody().getData());
    }

    @Test
    void update_rejectsBlankName() {
        PolicyUpdateRequest request = new PolicyUpdateRequest();
        request.setName("");
        request.setPriority(5);
        request.setLogicOp("AND");
        request.setAction("proceed");
        request.setMatchAll(false);
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("critical"));
        request.setConditions(Collections.singletonList(cond));

        ResponseEntity<BaseResponse<PolicyDetailVO>> response = controller.update(1L, request);

        assertNotNull(response.getBody());
        assertNull(response.getBody().getData());
    }

    @Test
    void update_rejectsNonPositivePriority() {
        PolicyUpdateRequest request = new PolicyUpdateRequest();
        request.setName("test-rule");
        request.setPriority(0);
        request.setLogicOp("AND");
        request.setAction("proceed");
        request.setMatchAll(false);
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("critical"));
        request.setConditions(Collections.singletonList(cond));

        ResponseEntity<BaseResponse<PolicyDetailVO>> response = controller.update(1L, request);

        assertNotNull(response.getBody());
        assertNull(response.getBody().getData());
    }

    @Test
    void create_acceptsValidRequest() {
        PolicyCreateRequest request = new PolicyCreateRequest();
        request.setName("test-rule");
        request.setPriority(5);
        request.setLogicOp("AND");
        request.setAction("proceed");
        request.setMatchAll(false);
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("critical"));
        request.setConditions(Collections.singletonList(cond));

        when(managementService.createRule(request)).thenReturn(42L);

        ResponseEntity<BaseResponse<Long>> response = controller.create(request);

        assertNotNull(response.getBody());
        assertEquals(42L, response.getBody().getData());
    }

    // ===== Finding E: /page reject invalid pageNo/pageSize =====

    @Test
    void page_rejectsPageNoLessThanOne() {
        ResponseEntity<BaseResponse<RulePageResult<PolicyDetailVO>>> response =
                controller.page(null, null, null, 0, 20);

        assertNotNull(response.getBody());
        assertNull(response.getBody().getData());
        assertNotNull(response.getBody().getCode());
    }

    @Test
    void page_rejectsPageSizeLessThanOne() {
        ResponseEntity<BaseResponse<RulePageResult<PolicyDetailVO>>> response =
                controller.page(null, null, null, 1, 0);

        assertNotNull(response.getBody());
        assertNull(response.getBody().getData());
        assertNotNull(response.getBody().getCode());
    }

    @Test
    void page_rejectsPageSizeGreaterThanHundred() {
        ResponseEntity<BaseResponse<RulePageResult<PolicyDetailVO>>> response =
                controller.page(null, null, null, 1, 101);

        assertNotNull(response.getBody());
        assertNull(response.getBody().getData());
        assertNotNull(response.getBody().getCode());
    }

    @Test
    void page_acceptsValidBounds() {
        RulePageResult<PolicyDetailVO> mockResult = new RulePageResult<>();
        mockResult.setRecords(Collections.emptyList());
        mockResult.setTotal(0L);
        mockResult.setPageNo(1);
        mockResult.setPageSize(20);
        mockResult.setPages(0L);

        when(managementService.pageRules(any())).thenReturn(mockResult);

        ResponseEntity<BaseResponse<RulePageResult<PolicyDetailVO>>> response =
                controller.page(null, null, null, 1, 20);

        assertNotNull(response.getBody());
        assertNotNull(response.getBody().getData());
    }

    // ===== Finding D: /validate rejects non-positive priority =====

    @Test
    void validate_returnsIssueForNonPositivePriority() {
        PolicyCreateRequest request = new PolicyCreateRequest();
        request.setName("test-rule");
        request.setPriority(0);
        request.setLogicOp("AND");
        request.setAction("proceed");
        request.setMatchAll(false);
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("critical"));
        request.setConditions(Collections.singletonList(cond));

        RuleValidationResult validationResult = new RuleValidationResult();
        validationResult.setValid(false);
        RuleValidationIssue issue = RuleValidationIssue.builder()
                .code("RULE_INVALID_PRIORITY")
                .severity("ERROR")
                .fieldPath("priority")
                .message("priority must be positive")
                .build();
        validationResult.setIssues(Collections.singletonList(issue));

        when(managementService.validateRule(request, null)).thenReturn(validationResult);

        ResponseEntity<BaseResponse<RuleValidationResult>> response =
                controller.validate(request, null);

        assertNotNull(response.getBody());
        assertNotNull(response.getBody().getData());
        assertFalse(response.getBody().getData().getValid());
        assertTrue(response.getBody().getData().getIssues().stream()
                .anyMatch(i -> "RULE_INVALID_PRIORITY".equals(i.getCode())));
    }

    // ===== I1: GlobalExceptionHandler preserves RULE_* error codes =====

    @Test
    void bizExceptionHandler_preservesRuleErrorCode() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        BusinessException ex = new BusinessException("RULE_TYPE_MISMATCH", "rule is not a trigger rule");

        BaseResponse<String> response = handler.bizExceptionHandler(ex);

        assertEquals("RULE_TYPE_MISMATCH", response.getCode());
        assertEquals("rule is not a trigger rule", response.getMessage());
    }

    @Test
    void bizExceptionHandler_preservesRuleNotFoundCode() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        BusinessException ex = new BusinessException("RULE_NOT_FOUND", "rule not found: 999");

        BaseResponse<String> response = handler.bizExceptionHandler(ex);

        assertEquals("RULE_NOT_FOUND", response.getCode());
    }

    // ===== I4: update / toggleEnabled / copy return PolicyDetailVO =====

    @Test
    void update_returnsPolicyDetailVO() {
        PolicyUpdateRequest request = new PolicyUpdateRequest();
        request.setName("test-rule");
        request.setPriority(5);
        request.setLogicOp("AND");
        request.setAction("proceed");
        request.setMatchAll(false);
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("critical"));
        request.setConditions(Collections.singletonList(cond));

        PolicyDetailVO vo = new PolicyDetailVO();
        vo.setId(1L);
        vo.setName("test-rule");

        when(managementService.updateRule(eq(1L), eq(request))).thenReturn(vo);

        ResponseEntity<BaseResponse<PolicyDetailVO>> response = controller.update(1L, request);

        assertNotNull(response.getBody());
        assertNotNull(response.getBody().getData());
        assertEquals(1L, response.getBody().getData().getId());
    }

    @Test
    void toggleEnabled_returnsPolicyDetailVO() {
        PolicyDetailVO vo = new PolicyDetailVO();
        vo.setId(1L);
        vo.setEnabled(true);

        when(managementService.toggleEnabled(1L, true)).thenReturn(vo);

        ResponseEntity<BaseResponse<PolicyDetailVO>> response = controller.toggleEnabled(1L, true);

        assertNotNull(response.getBody());
        assertNotNull(response.getBody().getData());
        assertEquals(1L, response.getBody().getData().getId());
        assertTrue(response.getBody().getData().getEnabled());
    }

    @Test
    void copy_returnsPolicyDetailVO() {
        PolicyDetailVO vo = new PolicyDetailVO();
        vo.setId(4L);
        vo.setName("ruleB-副本");

        when(managementService.copyRule(2L)).thenReturn(vo);

        ResponseEntity<BaseResponse<PolicyDetailVO>> response = controller.copy(2L);

        assertNotNull(response.getBody());
        assertNotNull(response.getBody().getData());
        assertEquals(4L, response.getBody().getData().getId());
        assertEquals("ruleB-副本", response.getBody().getData().getName());
    }

    // ===== C1: controller rejects empty vals =====

    @Test
    void create_rejectsEmptyVals() {
        PolicyCreateRequest request = new PolicyCreateRequest();
        request.setName("test-rule");
        request.setPriority(5);
        request.setLogicOp("AND");
        request.setAction("proceed");
        request.setMatchAll(false);
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.emptyList());
        request.setConditions(Collections.singletonList(cond));

        ResponseEntity<BaseResponse<Long>> response = controller.create(request);

        assertNotNull(response.getBody());
        assertNull(response.getBody().getData());
        assertNotNull(response.getBody().getCode());
    }

    @Test
    void create_rejectsAllBlankVals() {
        PolicyCreateRequest request = new PolicyCreateRequest();
        request.setName("test-rule");
        request.setPriority(5);
        request.setLogicOp("AND");
        request.setAction("proceed");
        request.setMatchAll(false);
        PolicyConditionRequest cond = new PolicyConditionRequest();
        cond.setKey("severity");
        cond.setOper("IN");
        cond.setVals(Collections.singletonList("  "));
        request.setConditions(Collections.singletonList(cond));

        ResponseEntity<BaseResponse<Long>> response = controller.create(request);

        assertNotNull(response.getBody());
        assertNull(response.getBody().getData());
    }
}
