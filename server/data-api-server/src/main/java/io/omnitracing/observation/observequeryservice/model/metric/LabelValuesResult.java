package io.omnitracing.observation.observequeryservice.model.metric;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * 查询 label 值的响应模型
 * 接口: POST /v1/api_server/label_values
 * data 为动态 key 的 Map，key 为 label 名称，value 为该 label 的所有值列表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class LabelValuesResult extends ObserveBaseResponse<Map<String, List<String>>> {

}
