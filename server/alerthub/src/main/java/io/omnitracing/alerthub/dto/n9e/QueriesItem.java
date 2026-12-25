package io.omnitracing.alerthub.dto.n9e;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * @create 2024/7/4 17:50
 */
@Data
public   class QueriesItem {

    @JsonProperty("severity")
    private int severity;

    @JsonProperty("prom_ql")
    private String promQl;
}
