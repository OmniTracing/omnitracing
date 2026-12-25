package io.omnitracing.alerthub.web.controller.req;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.io.Serializable;

@Data
public class GenMockIncidentReq implements Serializable {

    @JsonProperty("category")
    private String category;

    @JsonProperty("label_groups")
    private String[] labelGroups;

    @JsonProperty("severity")
    private Integer severity;

    @JsonProperty("metric_selects")
    private Object metricSelects;

    @JsonProperty("label_filters")
    private Object labelFilters;
}
