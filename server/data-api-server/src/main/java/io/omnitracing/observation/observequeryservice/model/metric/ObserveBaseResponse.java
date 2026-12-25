package io.omnitracing.observation.observequeryservice.model.metric;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * observe-data-serve 接口统一返回基类
 * 返回格式: {"code":"0","message":"ok","data":{...},"traceId":null,"success":true}
 *
 * @param <T> data 字段的具体类型
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ObserveBaseResponse<T> {

    private String code;
    private String message;
    private T data;
    private String traceId;
    private Boolean success;

    /**
     * 判断请求是否成功（code 等于 "0"）
     */
    public boolean isOk() {
        return "0".equals(code);
    }
}
