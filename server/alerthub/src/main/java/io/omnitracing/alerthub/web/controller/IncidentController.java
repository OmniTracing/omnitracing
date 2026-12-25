package io.omnitracing.alerthub.web.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.omnitracing.alerthub.common.enums.AuditSourceEnum;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.exception.ErrorCode;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.model.BasePageResponse;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.AiAnalysisService;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.req.*;
import io.omnitracing.alerthub.web.controller.resp.AnalysisSummaryVO;
import io.omnitracing.alerthub.web.controller.resp.IncidentAlertVO;
import io.omnitracing.alerthub.web.controller.resp.IncidentInfoVO;
import com.fasterxml.jackson.databind.JsonNode;
import io.omnitracing.alerthub.client.ai.dto.AnalysisSummaryRespDTO;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.Map;

/**
 * 故障管理
 */
@RestController
@RequestMapping("/incident")
public class IncidentController {

    /**
     * P0:
     * 4. 认领故障  ok
     * 5. 取消认领
     * 6. 手动关闭故障
     * 7. 重新打开故障
     * 11. 故障列表  0.5 ok
     * 10. 故障详情  ok
     * 13. 故障操作记录
     * 20. 故障关联告警列表
     * 2. 分派故障
     * 3. 添加处理人
     * 8. 临时屏蔽故障  ok
     * 9. 取消屏蔽故障  ok
     *
     * P1:
     * 1. 手动创建故障
     * 12. 评论故障
     * 14. 更新故障标题
     * 15. 更新故障描述
     * 16. 更新故障影响
     * 17. 更新故障根因
     * 18. 解决方案更新
     * 19. 严重程度更新
     */
    @Resource
    private IncidentService incidentService;

    @Resource
    private AiAnalysisService aiAnalysisService;

    /**
     * 认领故障
     */
    @PostMapping("/ack")
    public BaseResponse<?> ack(@RequestBody BatchIncidentIdsRequest request) throws BizException {
        incidentService.ack(request.getIncidentIds(), UserUtil.getUsername());
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    @PostMapping("/close")
    public BaseResponse<?> close(@RequestBody BatchIncidentIdsRequest request) throws BizException {
        incidentService.close(request.getIncidentIds(), UserUtil.getUsername(), AuditSourceEnum.CONSOLE.getName());
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 故障列表搜索
     */
    @PostMapping("/list")
    public BaseResponse<BasePageData<IncidentInfoVO>> list(@RequestBody IncidentPageSearchRequest request) throws BizException {
        return ApiRequestSession.createResponse(id -> BaseResponse.build(incidentService.searchIncidents(request)));
    }

    /**
     * 故障详情
     */
    @GetMapping("/info/{incident_id}")
    public BaseResponse<IncidentInfoVO> info(@PathVariable("incident_id") String incidentId) throws BizException {
        IncidentInfoVO result = incidentService.getIncidentInfo(incidentId);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(result));
    }

    /**
     * 添加处理人
     * {
     * "incident_id": "string",
     * "person_ids": [
     * 0
     * ],
     * "notify": {
     * "follow_preference": true,
     * "personal_channels": [
     * "email"
     * ],
     * "template_id": "string"
     * }
     * }
     */
    public BaseResponse<?> addResponder() {

        return null;
    }

    /**
     * 故障重新分派
     * {
     * "incident_id": "string",
     * "assigned_to": {
     * "person_ids": [
     * "string"
     * ],
     * "escalate_rule_id": "string",
     * "escalate_rule_name": "string",
     * "layer_idx": 0,
     * "layer_person_reset": {
     * "0": {
     * "team_ids": [
     * 0
     * ],
     * "person_ids": [
     * 0
     * ],
     * "schedule_to_role_ids": {
     * "{schedule_id}": [
     * 0
     * ]
     * }
     * }
     * },
     * "type": "assign"
     * }
     * }
     */
    public BaseResponse<?> assign() {


        return null;
    }

    /**
     * 关联告警列表
     */
    @GetMapping("/alert/list")
    public BasePageResponse<IncidentAlertVO> alertList(IncidentAlertReq req) throws BizException {
        Page<IncidentAlertVO> page = incidentService.listByIncident(req);
        return new BasePageResponse<>(new BasePageData<>(page.hasNext(), page.getRecords(), page.getTotal()));
    }

    /**
     * 屏蔽故障
     */
    @PostMapping("/snooze")
    public BaseResponse<?> snooze(@RequestBody SnoozeRequest request) throws BizException {
        if (request.getIncidentIds() == null || request.getIncidentIds().length == 0) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "incidentIds should not be empty");
        }
        incidentService.batchWakeOrSnoozed(request.getIncidentIds(), request.getMinutes());
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    /**
     * 取消屏蔽故障
     */
    @PostMapping("/wake")
    public BaseResponse<?> wake(@RequestBody BatchIncidentIdsRequest request) throws BizException {
        if (request.getIncidentIds() == null || request.getIncidentIds().length == 0) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "incidentIds should not be empty");
        }
        incidentService.batchWakeOrSnoozed(request.getIncidentIds(), 0);
        return ApiRequestSession.createResponse(id -> BaseResponse.build());
    }

    @PostMapping("/genMockJson")
    public BaseResponse<?> genMockJson(@RequestBody GenMockIncidentReq genMockIncidentReq) throws BizException {
        String mockJson = incidentService.genMockIncidentJson(genMockIncidentReq);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(Collections.singletonMap("mockIncidentJson", mockJson)));
    }
    /**
     * AI诊断报告
     */
    @GetMapping("/analysis/summary")
    public BaseResponse<AnalysisSummaryVO> analysisSummary(IncidentAlertReq req) {
        AssertUtils.isNotBlank(req.getIncidentid(), "incidentId 不应为空");
        AnalysisSummaryRespDTO summary = aiAnalysisService.getAnalysisSummary(req.getIncidentid());
        AnalysisSummaryVO vo = new AnalysisSummaryVO();
        vo.setAnalysisSummary(summary.getSummary());
        if (StringUtils.isNotBlank(summary.getSimplificationSummary())) {
            vo.setSimplificationSummary(this.extractSimplificationSummary(summary.getSimplificationSummary()));
        }
        return ApiRequestSession.createResponse(id -> BaseResponse.build(vo));
    }

    /**
     * 将原始 AI 诊断 JSON 转换为简化总结对象。
     * 原始 JSON 结构中外层通过 {@code summary} 节点包裹各字段：
     * summary.confidence / summary.alertDigest / summary.directCause / summary.keyEvidence / summary.recommendations
     */
    private AnalysisSummaryVO.SimplificationSummary extractSimplificationSummary(String simplificationSummary) {
        AnalysisSummaryVO.SimplificationSummary result = new AnalysisSummaryVO.SimplificationSummary();
        JsonNode root = JsonUtils.toJsonNode(simplificationSummary);
        if (root == null) {
            return result;
        }
        // 原始数据以 summary 节点包裹实际字段，若直接是字段本身则回退到根节点
        JsonNode summaryNode = root.has("summary") ? root.get("summary") : root;

        String summaryJson = JsonUtils.toString(summaryNode);
        return JsonUtils.toObject(summaryJson, AnalysisSummaryVO.SimplificationSummary.class);
    }

}
