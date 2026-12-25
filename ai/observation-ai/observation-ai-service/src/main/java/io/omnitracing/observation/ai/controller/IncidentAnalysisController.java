package io.omnitracing.observation.ai.controller;

import io.omnitracing.common.base.response.BaseResponse;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.enums.AnalysisStatusEnum;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.StructuredConclusionService;
import io.omnitracing.observation.ai.service.impl.IncidentAnalysisAsyncService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import io.omnitracing.observation.ai.utils.LoginUtils;
import io.omnitracing.observation.ai.vo.AnalysisStatusVO;
import io.omnitracing.observation.ai.vo.SubmitResultVO;
import io.omnitracing.observation.ai.vo.WorkflowRetriggerResultVO;
import io.omnitracing.observation.ai.vo.req.IncidentAnalysisSubmitReqVO;
import io.omnitracing.observation.ai.vo.req.WorkflowRetriggerReqVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

/**
 * 故障分析提交接口
 * <h3>流程</h3>
 * <ol>
 *   <li>AlertHub 调 /submit → 返回 {sessionId}</li>
 *   <li>前端拿到 sessionId 后调 /status → 根据状态分流</li>
 *   <li>DONE → 调消息查询接口获取 message_record</li>
 *   <li>PENDING/RUNNING → 调 /chat/stream/{sessionId}?pull=true 建立 SSE</li>
 * </ol>
 *
 * @date 2026/7/1
 */
@Slf4j
@RestController
@RequestMapping("/incident/analysis")
public class IncidentAnalysisController {

    @Resource
    private IncidentAnalysisAsyncService incidentAnalysisAsyncService;

    @Resource
    private AiIncidentAnalysisRecordService analysisRecordService;

    @Resource
    private StructuredConclusionService structuredConclusionService;

    /**
     * 提交诊断分析报告到对话记录中
     */
    @PostMapping("/submit")
    public BaseResponse<SubmitResultVO> submit(@RequestBody IncidentAnalysisSubmitReqVO submitReqVO) {
        String incidentId = submitReqVO.getIncidentId();

        AssertUtils.notBlank(incidentId, "incidentId不能为空");
        AiIncidentAnalysisRecord record = analysisRecordService.getByIncidentId(incidentId);
        AssertUtils.notNull(record,"分析记录不存在");
        AssertUtils.isTrue(AnalysisStatusEnum.DONE.getCode().equals(record.getAiAnalysisStatus()),"故障还未生成诊断报告");

        Long sessionId = incidentAnalysisAsyncService.submitAnalysisSummaryToSession(incidentId, LoginUtils.getStaffName(), record);
        return BaseResponse.build(new SubmitResultVO(sessionId));
    }

    /**
     * 查询分析状态（供前端调用）
     * 前端根据返回的 actionType 决定后续行为：
     * <ul>
     *   <li>VIEW_RESULT → 调用消息查询接口</li>
     *   <li>WATCH_STREAM → 建立 SSE 连接观看实时分析</li>
     *   <li>NEW_CHAT → 发起新会话，用户自行提问（不走 Kafka 链路）</li>
     * </ul>
     */
    @GetMapping("/status")
    public BaseResponse<AnalysisStatusVO> status(@RequestParam String incidentId) {
        AssertUtils.notBlank(incidentId, "incidentId不能为空");
        return BaseResponse.build(incidentAnalysisAsyncService.getAnalysisStatusVO(incidentId));
    }

    /**
     * 手动重新触发结构化结论生成
     */
    @PostMapping("/workflow/retrigger")
    public BaseResponse<WorkflowRetriggerResultVO> retriggerWorkflow(@RequestBody WorkflowRetriggerReqVO reqVO) {
        AssertUtils.notNull(reqVO, "reqVO不能为空");
        String incidentId = reqVO.getIncidentId();
        AssertUtils.notBlank(incidentId, "incidentId不能为空");

        String operator = LoginUtils.getStaffName();
        String workflowResult = structuredConclusionService.generateManually(incidentId, operator);
        return BaseResponse.build(new WorkflowRetriggerResultVO(workflowResult));
    }

}
