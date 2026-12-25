package io.omnitracing.observation.observequeryservice.model.metric;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * observe-data-serve 查询指标上报 label 接口响应模型
 * 接口: /v1/api_server/reported-label
 * data 为动态 key 的 Map，key 为指标名称，value 为该指标的 label key 列表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class ReportedLabelResult extends ObserveBaseResponse<Map<String, List<String>>> {

}
