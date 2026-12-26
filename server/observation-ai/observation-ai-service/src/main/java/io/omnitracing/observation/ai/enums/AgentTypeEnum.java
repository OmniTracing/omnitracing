package io.omnitracing.observation.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @date 2026/8/3
 * @description agent类型
 */
@AllArgsConstructor
@Getter
public enum AgentTypeEnum {

    KNOT("knot","knot平台"),
    DAVIS("davis","Davis SRE智能体"),
    ;

    String code;
    String desc;
}
