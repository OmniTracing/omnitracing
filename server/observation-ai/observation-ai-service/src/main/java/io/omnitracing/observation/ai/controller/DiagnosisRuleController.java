package io.omnitracing.observation.ai.controller;

import io.omnitracing.common.base.response.BaseResponse;
import io.omnitracing.observation.ai.dto.decision.*;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.service.DiagnosisDryRunService;
import io.omnitracing.observation.ai.service.DiagnosisPolicyService;
import io.omnitracing.observation.ai.service.DiagnosisRuleManagementService;
import io.omnitracing.observation.ai.service.impl.RuleFieldCatalog;
import io.omnitracing.observation.ai.utils.AssertUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 诊断规则管理接口。
 *
 * <p>底层统一走 {@link DiagnosisPolicyService},固定 {@code policyType=TRIGGER_RULE}。
 * 写操作(create/update/delete/toggleEnabled/sort)委托 {@link DiagnosisRuleManagementService},
 * 读操作与 dry-run 保留直走 {@link DiagnosisPolicyService}。</p>
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 * @since M1.6 移除 /meta 端点与 Registry 注入,校验改为内联(对齐 common 算子集)
 * @since M2.0 写操作委托 DiagnosisRuleManagementService;字段校验改用 RuleFieldCatalog
 * @since M2.0 Phase 3-7 新增 /page /meta /validate /simulate /batch-enabled /{id}/copy 端点
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/diagnosis/rules")
public class DiagnosisRuleController {

    private static final Set<String> VALID_ACTIONS = new HashSet<>(Arrays.asList("skip", "proceed"));

    private final DiagnosisPolicyService policyService;
    private final DiagnosisRuleManagementService managementService;
    private final RuleFieldCatalog fieldCatalog;
    private final DiagnosisDryRunService dryRunService;

    public DiagnosisRuleController(DiagnosisPolicyService policyService,
                                   DiagnosisRuleManagementService managementService,
                                   RuleFieldCatalog fieldCatalog,
                                   DiagnosisDryRunService dryRunService) {
        this.policyService = policyService;
        this.managementService = managementService;
        this.fieldCatalog = fieldCatalog;
        this.dryRunService = dryRunService;
    }

    @GetMapping
    public ResponseEntity<BaseResponse<List<PolicyDetailVO>>> list() {
        List<DiagnosisPolicy> policies = policyService.listByType(PolicyType.TRIGGER_RULE);
        return ResponseEntity.ok(BaseResponse.build(PolicyConverter.toDetailVOList(policies)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BaseResponse<PolicyDetailVO>> getById(@PathVariable Long id) {
        DiagnosisPolicy policy = policyService.getById(id);
        if (policy == null || policy.getPolicyType() != PolicyType.TRIGGER_RULE) {
            return ResponseEntity.ok(BaseResponse.build("404", "rule not found"));
        }
        return ResponseEntity.ok(BaseResponse.build(PolicyConverter.toDetailVO(policy)));
    }

    @PostMapping
    public ResponseEntity<BaseResponse<Long>> create(@RequestBody PolicyCreateRequest request) {
        String err = validate(request, true);
        if (err != null) {
            return ResponseEntity.ok(BaseResponse.build("400", err));
        }
        Long id = managementService.createRule(request);
        return ResponseEntity.ok(BaseResponse.build(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<BaseResponse<PolicyDetailVO>> update(@PathVariable Long id,
                                                          @RequestBody PolicyUpdateRequest request) {
        String err = validate(request, true);
        if (err != null) {
            return ResponseEntity.ok(BaseResponse.build("400", err));
        }
        PolicyDetailVO vo = managementService.updateRule(id, request);
        return ResponseEntity.ok(BaseResponse.build(vo));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<BaseResponse<Boolean>> delete(@PathVariable Long id,
                                                        @RequestParam(defaultValue = "false") boolean confirmed) {
        boolean ok = managementService.deleteRule(id, confirmed);
        return ResponseEntity.ok(BaseResponse.build(ok));
    }

    @PatchMapping("/{id}/enabled")
    public ResponseEntity<BaseResponse<PolicyDetailVO>> toggleEnabled(@PathVariable Long id,
                                                                @RequestParam boolean enabled) {
        PolicyDetailVO vo = managementService.toggleEnabled(id, enabled);
        return ResponseEntity.ok(BaseResponse.build(vo));
    }

    @PutMapping("/sort")
    public ResponseEntity<BaseResponse<List<PolicyDetailVO>>> sort(@RequestBody PolicySortRequest request) {
        if (request == null || CollectionUtils.isEmpty(request.getIds())) {
            return ResponseEntity.ok(BaseResponse.build("400", "ids is empty"));
        }
        List<PolicyDetailVO> sorted = managementService.sortRules(request.getIds());
        return ResponseEntity.ok(BaseResponse.build(sorted));
    }

    @PostMapping("/dry-run")
    public ResponseEntity<BaseResponse<DryRunResult>> dryRun(@RequestBody IncidentAnalysisDTO incidentAnalysisDTO) {
        AssertUtils.notNull(incidentAnalysisDTO,"incidentAnalysisDTO is null");
        DryRunResult result = dryRunService.dryRun(incidentAnalysisDTO);
        return ResponseEntity.ok(BaseResponse.build(result));
    }

    // ---------- Phase 3-7 新增端点 ----------

    @GetMapping("/page")
    public ResponseEntity<BaseResponse<RulePageResult<PolicyDetailVO>>> page(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        if (pageNo == null || pageNo < 1) {
            return ResponseEntity.ok(BaseResponse.build("400", "pageNo must be >= 1"));
        }
        if (pageSize == null || pageSize < 1 || pageSize > 100) {
            return ResponseEntity.ok(BaseResponse.build("400", "pageSize must be between 1 and 100"));
        }
        RulePageQuery query = new RulePageQuery();
        query.setKeyword(keyword);
        query.setEnabled(enabled);
        query.setAction(action);
        query.setPageNo(pageNo);
        query.setPageSize(pageSize);
        return ResponseEntity.ok(BaseResponse.build(managementService.pageRules(query)));
    }

    @GetMapping("/meta")
    public ResponseEntity<BaseResponse<RuleMetadataVO>> meta() {
        return ResponseEntity.ok(BaseResponse.build(managementService.getMetadata()));
    }

    @PostMapping("/validate")
    public ResponseEntity<BaseResponse<RuleValidationResult>> validate(
            @RequestBody PolicyCreateRequest request,
            @RequestParam(required = false) Long existingId) {
        AssertUtils.notNull(request, "request is null");
        return ResponseEntity.ok(BaseResponse.build(managementService.validateRule(request, existingId)));
    }

    @PostMapping("/simulate")
    public ResponseEntity<BaseResponse<RuleSimulationResult>> simulate(@RequestBody RuleSimulationRequest request) {
        AssertUtils.notNull(request, "request is null");
        return ResponseEntity.ok(BaseResponse.build(managementService.simulate(request)));
    }

    @PatchMapping("/batch-enabled")
    public ResponseEntity<BaseResponse<Boolean>> batchEnabled(@RequestBody BatchEnabledRequest request) {
        if (request == null || CollectionUtils.isEmpty(request.getIds()) || request.getEnabled() == null) {
            return ResponseEntity.ok(BaseResponse.build("400", "ids or enabled is empty"));
        }
        managementService.batchToggleEnabled(request.getIds(), request.getEnabled());
        return ResponseEntity.ok(BaseResponse.build(true));
    }

    @PostMapping("/{id}/copy")
    public ResponseEntity<BaseResponse<PolicyDetailVO>> copy(@PathVariable Long id) {
        PolicyDetailVO vo = managementService.copyRule(id);
        return ResponseEntity.ok(BaseResponse.build(vo));
    }

    private String validate(PolicyCreateRequest request, boolean requireAction) {
        if (request == null) {
            return "request is null";
        }
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            return "name is empty";
        }
        if (request.getPriority() != null && request.getPriority() <= 0) {
            return "priority must be a positive integer";
        }
        if (requireAction && (request.getAction() == null || !VALID_ACTIONS.contains(request.getAction().trim().toLowerCase()))) {
            return "invalid action, allowed: skip/proceed";
        }
        String matchAllErr = validateMatchAll(request.getMatchAll(), request.getConditions());
        if (matchAllErr != null) {
            return matchAllErr;
        }
        return validateConditions(request.getConditions());
    }

    private String validate(PolicyUpdateRequest request, boolean requireAction) {
        if (request == null) {
            return "request is null";
        }
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            return "name is empty";
        }
        if (request.getPriority() != null && request.getPriority() <= 0) {
            return "priority must be a positive integer";
        }
        if (requireAction && (request.getAction() == null || !VALID_ACTIONS.contains(request.getAction().trim().toLowerCase()))) {
            return "invalid action, allowed: skip/proceed";
        }
        String matchAllErr = validateMatchAll(request.getMatchAll(), request.getConditions());
        if (matchAllErr != null) {
            return matchAllErr;
        }
        return validateConditions(request.getConditions());
    }

    /**
     * matchAll 一致性校验:matchAll=true 要求空条件,matchAll=false 要求非空条件。
     */
    private String validateMatchAll(Boolean matchAll, List<PolicyConditionRequest> conditions) {
        boolean isMatchAll = Boolean.TRUE.equals(matchAll);
        boolean hasConditions = !CollectionUtils.isEmpty(conditions);
        if (isMatchAll && hasConditions) {
            return "matchAll=true requires empty conditions";
        }
        if (!isMatchAll && !hasConditions) {
            return "matchAll=false requires non-empty conditions";
        }
        return null;
    }

    /**
     * 条件校验:key 和 oper 通过 {@link RuleFieldCatalog} 校验。
     */
    private String validateConditions(List<PolicyConditionRequest> conditions) {
        if (CollectionUtils.isEmpty(conditions)) {
            return null;
        }
        for (int i = 0; i < conditions.size(); i++) {
            PolicyConditionRequest c = conditions.get(i);
            if (c == null) {
                return "condition[" + i + "] is null";
            }
            if (c.getKey() == null || c.getKey().trim().isEmpty()) {
                return "condition[" + i + "] key is empty";
            }
            if (!fieldCatalog.isSupportedField(c.getKey())) {
                return "condition[" + i + "] key '" + c.getKey() + "' is not supported";
            }
            if (c.getOper() == null || c.getOper().trim().isEmpty()) {
                return "condition[" + i + "] oper is empty";
            }
            if (!fieldCatalog.isSupportedOperator(c.getKey(), c.getOper())) {
                return "condition[" + i + "] oper '" + c.getOper() + "' is not supported for key '" + c.getKey() + "'";
            }
            if (c.getVals() == null || c.getVals().isEmpty()
                    || c.getVals().stream().allMatch(v -> v == null || v.trim().isEmpty())) {
                return "condition[" + i + "] vals is empty or blank";
            }
        }
        return null;
    }
}
