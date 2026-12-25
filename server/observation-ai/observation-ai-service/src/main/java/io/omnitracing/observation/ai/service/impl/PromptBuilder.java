package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 首轮 system prompt 拼接工具(M1 最小骨架)。
 *
 * <p>当前用模板字符串拼接 incident 关键字段;后续 F 模块或 prompt 域接入后
 * 替换为模板引擎 / 规则配置驱动。</p>
 *
 * <p>TODO(模块 F / prompt 域):换成可配置模板、注入规则上下文、支持多语言。</p>
 *
 * @since M1.2 模块 C 串通骨架
 */
@Component
public class PromptBuilder {

    @Resource
    private DiagnosisAppConfig diagnosisAppConfig;

    /**
     * 构建公共首轮诊断的 system prompt。
     *
     * @param incidentAnalysisDTO
     * @return system 角色消息文本
     * @since M1.2 模块 C 串通骨架
     */
    public String buildPublicInitialPrompt(IncidentAnalysisDTO incidentAnalysisDTO) {
        StringBuilder sb = new StringBuilder(512);
        sb.append("结合以下信息,帮我分析一下这个故障。\n\n");
        sb.append("故障ID: ").append(nullSafe(incidentAnalysisDTO.getIncidentId())).append('\n');
        sb.append("严重程度: ").append(nullSafe(incidentAnalysisDTO.getSeverity())).append('\n');
        sb.append("故障标题: ").append(nullSafe(incidentAnalysisDTO.getTitle())).append('\n');
        sb.append("故障描述: ").append(nullSafe(incidentAnalysisDTO.getDescription())).append('\n');
        return sb.toString();
    }

    /**
     * 构建背景知识 prompt。
     *
     * @param lastMsgContent
     * @return
     */
    public String buildBackgroundKnowledgePrompt(String lastMsgContent) {
        return String.format(diagnosisAppConfig.getAiConversationBackground(),lastMsgContent);
    }

    private static String nullSafe(String s) {
        return s == null ? "-" : s;
    }
}
