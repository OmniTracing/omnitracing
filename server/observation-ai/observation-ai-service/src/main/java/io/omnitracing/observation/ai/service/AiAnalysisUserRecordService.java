package io.omnitracing.observation.ai.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.observation.ai.entity.AiAnalysisUserRecord;

import java.util.List;

/**
 * 用户分析记录服务接口
 * 用于标记用户是否已消费过某个故障的分析结果
 *
 * @date 2026/7/1
 */
public interface AiAnalysisUserRecordService extends IService<AiAnalysisUserRecord> {

    /**
     * 根据故障ID和用户名查询用户分析记录
     *
     * @param incidentId 故障id
     * @param username   用户名
     * @return 用户分析记录，未找到返回null
     */
    AiAnalysisUserRecord getByIncidentIdAndUsername(String incidentId, String username);

    /**
     * 保存用户分析记录
     *
     * @param incidentId 故障id
     * @param username   用户名
     * @param sessionId  会话id
     * @return 保存的记录
     */
    AiAnalysisUserRecord saveRecord(String incidentId, String username, Long sessionId);

    /**
     * 根据故障ID查询所有用户分析记录
     *
     * @param incidentId 故障id
     * @return 用户分析记录列表
     */
    List<AiAnalysisUserRecord> listByIncidentId(String incidentId);
}