package io.omnitracing.alerthub.dto.n9e;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * @create 2024/7/4 17:36
 */
@Data
public class AlertRuleAddRsp {

    @JsonProperty("id")
    private String id;

    @JsonProperty("name")
    private String name;

}
