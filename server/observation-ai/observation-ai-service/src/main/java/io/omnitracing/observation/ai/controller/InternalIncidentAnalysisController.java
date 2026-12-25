/*
 * Copyright 2026 The OmniTracing Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.omnitracing.observation.ai.controller;

import io.omnitracing.common.base.response.BaseResponse;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.facade.dto.req.AnalysisSummaryReqDTO;
import io.omnitracing.observation.ai.facade.dto.req.BatchAnalysisSummaryReqDTO;
import io.omnitracing.observation.ai.facade.dto.req.IncidentAnalysisSubmitReqDTO;
import io.omnitracing.observation.ai.facade.dto.resp.AnalysisSummaryRespDTO;
import io.omnitracing.observation.ai.facade.dto.resp.BatchAnalysisSummaryRespDTO;
import io.omnitracing.observation.ai.facade.dto.resp.IncidentAnalysisSubmitRespDTO;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.impl.IncidentAnalysisAsyncService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Service-to-service endpoints consumed by {@code alerthub}.
 *
 * <p>These replace the Dubbo facades {@code IncidentAnalysisFacade} and
 * {@code AnalysisSummaryFacade} (ADR-0002: inter-service calls go over HTTP on cluster DNS).
 * The Dubbo implementations were dropped when this module was migrated, but no HTTP
 * replacement was added, which left {@code IncidentAnalysisAsyncService#processSubmit}
 * without any caller and alerthub without its AI-summary data. This controller restores
 * those three operations with the same semantics, method for method.
 *
 * <p>Why not reuse {@code IncidentAnalysisController#submit}: it is a different operation.
 * That endpoint pushes an <em>already finished</em> report into a chat session, requires
 * status DONE, and reads the user from the gateway identity header. The Dubbo
 * {@code submit} <em>starts</em> an analysis and takes the username in the request body,
 * because the caller is a service, not a browser.
 *
 * <p>Exposure: the {@code /internal/**} prefix must not be routed by the public Ingress.
 * The identity interceptor does not reject requests, so these endpoints rely on network
 * boundaries — same trust model the Dubbo port had.
 */
@RestController
@RequestMapping("/internal/v1/incident-analysis")
public class InternalIncidentAnalysisController {

    @Resource
    private IncidentAnalysisAsyncService incidentAnalysisAsyncService;

    @Resource
    private AiIncidentAnalysisRecordService aiIncidentAnalysisRecordService;

    /** Was {@code IncidentAnalysisFacade#submit}: starts an analysis for an incident. */
    @PostMapping("/submit")
    public BaseResponse<IncidentAnalysisSubmitRespDTO> submit(@RequestBody IncidentAnalysisSubmitReqDTO req) {
        AssertUtils.notNull(req, "请求参数不能为空");
        AssertUtils.notNull(req.getIncidentId(), "incidentID不能为空");
        AssertUtils.notNull(req.getUsername(), "username不能为空");

        Long sessionId = incidentAnalysisAsyncService.processSubmit(req.getIncidentId(), req.getUsername());
        return BaseResponse.build(IncidentAnalysisSubmitRespDTO.builder().sessionId(sessionId).build());
    }

    /** Was {@code AnalysisSummaryFacade#getSummary}: latest summary for one incident. */
    @PostMapping("/summary")
    public BaseResponse<AnalysisSummaryRespDTO> summary(@RequestBody AnalysisSummaryReqDTO req) {
        AssertUtils.notNull(req, "analysisSummaryDTO不能为空");
        AssertUtils.notNull(req.getIncidentId(), "incidentId不能为空");

        AiIncidentAnalysisRecord record = aiIncidentAnalysisRecordService.getByIncidentId(req.getIncidentId());
        // No record is not an error: alerthub renders "not diagnosed yet".
        AnalysisSummaryRespDTO resp = AnalysisSummaryRespDTO.builder()
                .summary(record != null ? record.getAnalysisSummary() : null)
                .simplificationSummary(record != null ? record.getSimplificationSummary() : null)
                .build();
        return BaseResponse.build(resp);
    }

    /**
     * Was {@code AnalysisSummaryFacade#getBatchAnalysisSummary}: for each requested id,
     * whether a completed pre-diagnosis exists. Every requested id appears in the result.
     */
    @PostMapping("/summary/batch")
    public BaseResponse<BatchAnalysisSummaryRespDTO> batchSummary(@RequestBody BatchAnalysisSummaryReqDTO req) {
        AssertUtils.notNull(req, "batchAnalysisSummaryDTO不能为空");
        List<String> incidentIds = req.getIncidentIds();
        AssertUtils.notNull(incidentIds, "incidentIds不能为空");

        Map<String, Boolean> result = new HashMap<>();
        if (!incidentIds.isEmpty()) {
            Set<String> diagnosed = aiIncidentAnalysisRecordService.findDiagnosedIncidentIds(incidentIds);
            for (String id : incidentIds) {
                result.put(id, diagnosed.contains(id));
            }
        }
        return BaseResponse.build(BatchAnalysisSummaryRespDTO.builder().result(result).build());
    }
}
