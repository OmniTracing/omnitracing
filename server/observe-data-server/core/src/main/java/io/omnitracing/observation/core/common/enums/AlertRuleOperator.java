package io.omnitracing.observation.core.common.enums;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2025/11/19 16:41
 * @description TODO
 */
@Getter
@AllArgsConstructor
public enum AlertRuleOperator {

    @JsonProperty("==")
    EQL("==", "等于"),

    @JsonProperty("!=")
    NEQ("!=", "不等于"),

    @JsonProperty(">")
    GTR(">", "大于"),

    @JsonProperty("<")
    LSS("<", "小于"),

    @JsonProperty(">=")
    GTE(">=", "大于等于"),

    @JsonProperty("<=")
    LTE("<=", "小于等于"),

    @JsonProperty("MomWave")
    MomWave("MomWave", "环比波动"),

    @JsonProperty("MomUp")
    MomUp("MomUp", "环比上升"),

    @JsonProperty("MomDown")
    MomDown("MomDown", "环比下降"),
    ;

    public static final String BaseOperatorFormat = "%s %s %s";

    public static final String MomWaveFormat = "abs(round(%s) / round(%s offset %s ) * 100 - 100)";

    public static final String MomUpFormat   = "abs(round(%s) / round(%s offset %s ) * 100 - 100 > 0)";

    public static final String MomDownFormat = "abs(round(%s) / round(%s offset %s ) * 100 - 100 < 0)";

    final String op;

    final String name;

    public boolean isMom(){
        switch (this) {
            case MomWave:
            case MomUp:
            case MomDown:
                return true;
            default:
                return false;
        }
    }
}
