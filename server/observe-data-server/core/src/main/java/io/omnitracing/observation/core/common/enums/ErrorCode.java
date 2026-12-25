package io.omnitracing.observation.core.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2025/10/14 16:32
 * @description TODO
 */
@Getter
@AllArgsConstructor
public enum ErrorCode {

    // 系统自身错误
    REMOTE_CALL_ERROR("010014", "依赖远程接口调用失败"),

    CLIENT_ERROR("010400", "Invalid Api Parameter: "),
    SERVER_INTERNAL_ERROR("010500",  "Internal Server Error"),

    // metric指标相关错误
    METRIC_TYPE_ERROR("1001", "metric type error"),
    METRIC_GROUP_ERROR("1002", "metric group error"),
    METRIC_LABEL_ERROR("1003", "metric label filter error"),
    METRIC_COMPUTE_ERROR("1004", "metric compute error"),



    ;

    private final String code;
    private final String message;

}
