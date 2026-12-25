package io.omnitracing.observation.ai.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.observation.ai.entity.AiAnalysisUserRecord;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.entity.AiMessageRecord;
import io.omnitracing.observation.ai.enums.AnalysisStatusEnum;
import io.omnitracing.observation.ai.enums.SenderTypeEnum;
import io.omnitracing.observation.ai.mapper.AiIncidentAnalysisRecordMapper;
import io.omnitracing.observation.ai.service.AiAnalysisUserRecordService;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.AiMessageRecordService;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 系统自动生成的故障初始排查报告服务实现
 *
 * @date 2026/6/30
 */
@Service
public class AiIncidentAnalysisRecordServiceImpl extends ServiceImpl<AiIncidentAnalysisRecordMapper, AiIncidentAnalysisRecord> implements AiIncidentAnalysisRecordService {

    @Resource
    private AiMessageRecordService aiMessageRecordService;

    @Resource
    private AiAnalysisUserRecordService userRecordService;

    @Override
    public java.util.Set<String> findDiagnosedIncidentIds(List<String> incidentIds) {
        if (incidentIds == null || incidentIds.isEmpty()) {
            return java.util.Collections.emptySet();
        }
        return this.lambdaQuery()
                .in(AiIncidentAnalysisRecord::getIncidentId, incidentIds)
                .eq(AiIncidentAnalysisRecord::getIsDeleted, 0L)
                .eq(AiIncidentAnalysisRecord::getAiAnalysisStatus, AnalysisStatusEnum.DONE.getCode())
                .select(AiIncidentAnalysisRecord::getIncidentId, AiIncidentAnalysisRecord::getAnalysisSummary)
                .list()
                .stream()
                .filter(r -> org.apache.commons.lang3.StringUtils.isNotBlank(r.getAnalysisSummary()))
                .map(AiIncidentAnalysisRecord::getIncidentId)
                .collect(Collectors.toSet());
    }

    @Override
    public boolean updateAnalysisSummary(String sessionId, String analysisSummary) {
        return this.getBaseMapper().updateAnalysisSummary(sessionId, analysisSummary) == 1;
    }

    @Override
    public boolean updateStatusToFailed(String aiConversationId) {
        return this.casUpdateStatus(aiConversationId,
                AnalysisStatusEnum.RUNNING.getCode(),
                AnalysisStatusEnum.FAILED.getCode(),
                null,
                null,
                null);
    }

    @Override
    public boolean updateStatusToRunning(String aiConversationId) {
        return this.casUpdateStatus(aiConversationId,
                AnalysisStatusEnum.PENDING.getCode(),
                AnalysisStatusEnum.RUNNING.getCode(),
                null,
                null,
                null);
    }

    @Override
    public boolean updateStatusToFinish(String aiConversationId, String remoteMessageId) {
        return this.casUpdateStatus(aiConversationId,
                AnalysisStatusEnum.RUNNING.getCode(),
                AnalysisStatusEnum.DONE.getCode(),
                remoteMessageId,
                null,
                null);
    }

    @Override
    public boolean casUpdateStatus(String sessionId, String fromStatus, String toStatus, String remoteMessageId, String errorCode, String errorMessage) {
        return this.getBaseMapper().casUpdateStatus(sessionId, fromStatus, toStatus, remoteMessageId, errorCode, errorMessage) == 1;
    }

    @Override
    public int acquireLease(String sessionId, Integer expectedVersion, String leaseOwner, Date leaseExpiresAt) {
        return this.getBaseMapper().acquireLease(sessionId, expectedVersion, leaseOwner, leaseExpiresAt);
    }

    @Override
    public AiIncidentAnalysisRecord createRecord(String aiConversationId,
                                                  String incidentId, Long hitRuleId) {
        Objects.requireNonNull(aiConversationId, "aiSessionId不能为空");
        Objects.requireNonNull(incidentId, "incidentId不能为空");

        AiIncidentAnalysisRecord record = new AiIncidentAnalysisRecord();
        record.setAiConversationId(aiConversationId);
        record.setAiAnalysisStatus(AnalysisStatusEnum.PENDING.getCode());
        record.setIncidentId(incidentId);
        record.setHitRuleId(hitRuleId);
        save(record);
        return record;
    }

    @Override
    public Long getSessionIdByRecord(AiIncidentAnalysisRecord record) {
        if (record == null || record.getIncidentId() == null) {
            return null;
        }
        List<AiAnalysisUserRecord> userRecords = userRecordService.listByIncidentId(record.getIncidentId());
        if (userRecords != null && !userRecords.isEmpty()) {
            return userRecords.get(0).getSessionId();
        }
        return null;
    }

    @Override
    public void updateStatus(Long id, String status) {
        Objects.requireNonNull(id, "id不能为空");
        Objects.requireNonNull(status, "status不能为空");
        lambdaUpdate()
                .eq(AiIncidentAnalysisRecord::getId, id)
                .set(AiIncidentAnalysisRecord::getAiAnalysisStatus, status)
                .update();
    }

    @Override
    public void markStarted(Long id, LocalDateTime startedAt) {
        Objects.requireNonNull(id, "id不能为空");
        Objects.requireNonNull(startedAt, "startedAt不能为空");
        lambdaUpdate()
                .eq(AiIncidentAnalysisRecord::getId, id)
                .set(AiIncidentAnalysisRecord::getStartedAt, startedAt)
                .set(AiIncidentAnalysisRecord::getAiAnalysisStatus, AnalysisStatusEnum.RUNNING.getCode())
                .update();
    }

    @Override
    public void markCompleted(Long id, LocalDateTime completedAt) {
        Objects.requireNonNull(id, "id不能为空");
        Objects.requireNonNull(completedAt, "completedAt不能为空");
        lambdaUpdate()
                .eq(AiIncidentAnalysisRecord::getId, id)
                .set(AiIncidentAnalysisRecord::getCompletedAt, completedAt)
                .set(AiIncidentAnalysisRecord::getAiAnalysisStatus, AnalysisStatusEnum.DONE.getCode())
                .update();
    }

    @Override
    public AiIncidentAnalysisRecord getByAiSessionId(String aiSessionId) {
        Objects.requireNonNull(aiSessionId, "aiSessionId不能为空");
        return lambdaQuery()
                .eq(AiIncidentAnalysisRecord::getAiConversationId, aiSessionId)
                .eq(AiIncidentAnalysisRecord::getIsDeleted, 0L)
                .one();
    }

    @Override
    public List<AiIncidentAnalysisRecord> listByIncidentId(String incidentId) {
        Objects.requireNonNull(incidentId, "incidentId不能为空");
        return lambdaQuery()
                .eq(AiIncidentAnalysisRecord::getIncidentId, incidentId)
                .eq(AiIncidentAnalysisRecord::getIsDeleted, 0L)
                .orderByDesc(AiIncidentAnalysisRecord::getCreatedAt)
                .list();
    }

    @Override
    public AiIncidentAnalysisRecord getByIncidentId(String incidentId) {
        Objects.requireNonNull(incidentId, "incidentId不能为空");
        return lambdaQuery()
                .eq(AiIncidentAnalysisRecord::getIncidentId, incidentId)
                .eq(AiIncidentAnalysisRecord::getIsDeleted, 0L)
                .orderByDesc(AiIncidentAnalysisRecord::getCreatedAt)
                .last("LIMIT 1")
                .one();
    }

    @Override
    public String getAnalysisContent(String aiSessionId) {
        Objects.requireNonNull(aiSessionId, "aiConversationId不能为空");
        AiIncidentAnalysisRecord record = getByAiSessionId(aiSessionId);
        if (record == null) {
            return null;
        }
        Long sessionId = getSessionIdByRecord(record);
        if (sessionId == null) {
            return null;
        }
        List<AiMessageRecord> messages = aiMessageRecordService.listBySessionId(sessionId)
                .stream()
                .filter(m -> SenderTypeEnum.AI.getCode().equals(m.getSenderType()))
                .collect(Collectors.toList());
        if (messages.isEmpty()) {
            return null;
        }
        return messages.stream()
                .map(AiMessageRecord::getContent)
                .collect(Collectors.joining("\n"));
    }

    @Override
    public String getAnalysisSummary(String aiSessionId) {
        Objects.requireNonNull(aiSessionId, "aiSessionId不能为空");
        AiIncidentAnalysisRecord record = getByAiSessionId(aiSessionId);
        return record != null ? record.getAnalysisSummary() : null;
    }

    @Override
    public void deleteById(Long id) {
        Objects.requireNonNull(id, "id不能为空");
        baseMapper.logicDeleteById(id);
    }

    @Override
    public int saveWorkflowResult(String aiConversationId, String workflowResult) {
        Objects.requireNonNull(aiConversationId, "aiConversationId不能为空");
        Objects.requireNonNull(workflowResult, "workflowResult不能为空");
        if (workflowResult.trim().isEmpty()) {
            throw new IllegalArgumentException("workflowResult不能为空");
        }
        return this.getBaseMapper().casUpdateWorkflowResult(aiConversationId, workflowResult);
    }
}