package io.omnitracing.observation.observequeryservice.model.trace;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TraceQueryRequest {

    private String service;
    private String operation;
    private Long start;
    private Long end;
    private Integer limit;
}
