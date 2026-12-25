package io.omnitracing.observation.core.web.request;

import lombok.Data;

@Data
public class LogFieldValuesRequest extends LogQueryBaseRequest {
    private String field;

    private int limit;
}
