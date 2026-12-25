package io.omnitracing.alerthub.dto.n9e;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @create 2024/7/4 17:46
 */
@Data
public class RuleConfig {

    @JsonProperty("severity")
    private int severity;

    @JsonProperty("inhibit")
    private boolean inhibit;

    @JsonProperty("algo_params")
    private Object algoParams;

    @JsonProperty("prom_ql")
    private String promQl;

    @JsonProperty("queries")
    private List<QueriesItem> queries;

}
