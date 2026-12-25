package io.omnitracing.observation.core.common.enums.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2025/10/14 15:47
 * @description TODO
 */
@Getter
@AllArgsConstructor
public enum LabelOperate {
    @JsonProperty("=")
    EQ("="),

    @JsonProperty("!=")
    NEQ("!="),

    @JsonProperty("=~")
    RE("=~"),

    @JsonProperty("!~")
    NRE("!~"),

    @JsonProperty("==")
    EQA("=="),

    @JsonProperty("exists")
    EXISTS("exists"),

    @JsonProperty("!exists")
    NEXISTS("!exists"),
    ;

    final String op;
}
