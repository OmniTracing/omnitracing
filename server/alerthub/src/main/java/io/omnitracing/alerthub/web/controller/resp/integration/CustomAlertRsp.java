package io.omnitracing.alerthub.web.controller.resp.integration;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 自定义webhook
 * @create 2024/4/22 19:47
 */
@Data
public class CustomAlertRsp {

    @JsonProperty("severity")
    private String severity;

    @JsonProperty("title")
    private String title;

    @JsonProperty("description")
    private String description;

    @JsonProperty("startTime")
    private Long startTime;

    @JsonProperty("recoverTime")
    private Long recoverTime;

    @JsonProperty("status")
    private String status;

    @JsonProperty("labels")
    private Map<String, Object> labels;

    /**
     *  告警接收人, ioa英文名
     */
    @JsonProperty("receivers")
    private List<String> receivers;
}
