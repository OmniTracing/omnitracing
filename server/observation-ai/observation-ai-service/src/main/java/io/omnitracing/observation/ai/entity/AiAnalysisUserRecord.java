package io.omnitracing.observation.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @date 2026/7/1
 * @description 用户分析记录实体,用于标记用户是否已消费过某个故障的分析结果，避免重复分析
 */
@Data
@TableName("obs_ai_analysis_user_record")
public class AiAnalysisUserRecord {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 故障id
     */
    private String incidentId;

    /**
     * 用户名
     */
    private String username;

    /**
     * 会话id
     */
    private Long sessionId;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}