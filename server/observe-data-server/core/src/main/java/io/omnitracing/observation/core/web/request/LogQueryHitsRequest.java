package io.omnitracing.observation.core.web.request;

import lombok.Data;

@Data
public class LogQueryHitsRequest extends LogQueryBaseRequest {

    private String field;

    private int fields_limit = 5;

    // 默认60s, 前端从全局步长控件读取， 保持一致
    private int step = 60;
}
