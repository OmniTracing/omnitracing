package io.omnitracing.observation.ai.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.observation.ai.entity.AiAnalysisUserRecord;
import io.omnitracing.observation.ai.mapper.AiAnalysisUserRecordMapper;
import io.omnitracing.observation.ai.service.AiAnalysisUserRecordService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

/**
 * 用户分析记录服务实现
 *
 * @date 2026/7/1
 */
@Slf4j
@Service
public class AiAnalysisUserRecordServiceImpl extends ServiceImpl<AiAnalysisUserRecordMapper, AiAnalysisUserRecord> implements AiAnalysisUserRecordService {

    @Override
    public AiAnalysisUserRecord getByIncidentIdAndUsername(String incidentId, String username) {
        Objects.requireNonNull(incidentId, "incidentId不能为空");
        Objects.requireNonNull(username, "username不能为空");
        return lambdaQuery()
                .eq(AiAnalysisUserRecord::getIncidentId, incidentId)
                .eq(AiAnalysisUserRecord::getUsername, username)
                .one();
    }

    @Override
    public AiAnalysisUserRecord saveRecord(String incidentId, String username, Long sessionId) {
        Objects.requireNonNull(incidentId, "incidentId不能为空");
        Objects.requireNonNull(username, "username不能为空");
        AiAnalysisUserRecord existing = getByIncidentIdAndUsername(incidentId, username);
        if (existing != null) {
            return existing;
        }
        AiAnalysisUserRecord record = new AiAnalysisUserRecord();
        record.setIncidentId(incidentId);
        record.setUsername(username);
        record.setSessionId(sessionId);
        try {
            save(record);
        } catch (DuplicateKeyException e) {
            // 并发场景下被其他线程抢先插入，重新查询返回已有记录
            log.warn("并发插入冲突, 重新查询已有记录, incidentId={}, username={}", incidentId, username);
            return getByIncidentIdAndUsername(incidentId, username);
        }
        return record;
    }

    @Override
    public List<AiAnalysisUserRecord> listByIncidentId(String incidentId) {
        Objects.requireNonNull(incidentId, "incidentId不能为空");
        return lambdaQuery()
                .eq(AiAnalysisUserRecord::getIncidentId, incidentId)
                .list();
    }
}