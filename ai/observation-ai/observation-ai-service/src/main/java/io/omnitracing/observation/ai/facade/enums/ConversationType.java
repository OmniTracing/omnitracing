package io.omnitracing.observation.ai.facade.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Knot 对话类型:区分系统触发(团队)与用户主动发起(个人)。
 *
 * @since M2.5
 */
@AllArgsConstructor
@Getter
public enum ConversationType {

    /** 团队对话:系统触发(Kafka 告警自动诊断),chatUser = agentTeamUser */
    TEAM("TEAM"),
    /** 个人对话:用户主动发起(ChatController),chatUser = 真实用户 */
    PERSONAL("PERSONAL"),
    ;

    String code;
}
