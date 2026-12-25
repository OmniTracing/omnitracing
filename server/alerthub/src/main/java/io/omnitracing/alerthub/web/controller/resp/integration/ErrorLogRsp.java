package io.omnitracing.alerthub.web.controller.resp.integration;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Map;

@Data
public class ErrorLogRsp {

	@JsonProperty("datasourceType")
	private String datasourceType;

	@JsonProperty("flinkStreamKey")
	private String flinkStreamKey;

	@JsonProperty("datasourceId")
	private long datasourceId;

	@JsonProperty("description")
	private String description;

	@JsonProperty("attributes")
	private Map<String, String> attributes;

	@JsonProperty("startTime")
	private long startTime;

	@JsonProperty("datasourceName")
	private String datasourceName;

	@JsonProperty("title")
	private String title;

	@JsonProperty("flinkStreamCount")
	private long flinkStreamCount;

	@JsonProperty("labels")
	private Map<String, String> labels;

	@JsonProperty("status")
	private String status;

	@JsonProperty("severity")
	private String severity;
}
