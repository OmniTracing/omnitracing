package io.omnitracing.observation.observequeryservice.model.log;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogQueryRequest {

    private String query;
    private Long start;
    private Long end;
    @Builder.Default
    private Integer limit = 50;
    @Builder.Default
    private Integer offset = 0;
    @Builder.Default
    private Integer sortType = 1;
    private String direction;
}
