package io.omnitracing.alerthub.web.controller.resp.integration;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 云产品指标类告警
 */
@Data
public class TcopMetricAlertRsp {

	@JsonProperty("recoverTime")
	private String recoverTime;

	@JsonProperty("alarmStatus")
	private Integer alarmStatus;

	@JsonProperty("alarmType")
	private String alarmType;

	@JsonFormat(locale = "zh", timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
	@JsonProperty("firstOccurTime")
	private Date firstOccurTime;

	@JsonProperty("durationTime")
	private int durationTime;

	@JsonProperty("policyDetailURL")
	private String policyDetailURL;

	@JsonProperty("sessionId")
	private String sessionId;

	@JsonProperty("alarmObjInfo")
	private AlarmObjInfo alarmObjInfo;

	@JsonProperty("alarmPolicyInfo")
	private AlarmPolicyInfo alarmPolicyInfo;

	@Data
	public static class AlarmObjInfo{

		@JsonProperty("appId")
		private String appId;

		@JsonProperty("namespace")
		private String namespace;

		@JsonProperty("uin")
		private String uin;

		@JsonProperty("region")
		private String region;

		@JsonProperty("dimensions")
		private JsonNode dimensions;

	}

	@Data
	public static class AlarmPolicyInfo {

		@JsonProperty("policyId")
		private String policyId;

		@JsonProperty("policyName")
		private String policyName;

		@JsonProperty("policyType")
		private String policyType;

		@JsonProperty("tag")
		private List<Object> tag;

		@JsonProperty("conditions")
		private JsonNode conditions;

		@JsonProperty("policyTypeCName")
		private String policyTypeCName;

		@JsonProperty("policyTypeEname")
		private String policyTypeEname;
	}




}
