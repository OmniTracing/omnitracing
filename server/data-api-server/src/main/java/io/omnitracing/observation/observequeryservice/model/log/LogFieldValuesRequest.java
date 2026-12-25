package io.omnitracing.observation.observequeryservice.model.log;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogFieldValuesRequest {

    private String query;
    private String field;
    private Integer limit;
    private Long start;
    private Long end;
}
