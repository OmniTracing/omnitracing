package io.omnitracing.observation.core.common.base;

import lombok.Getter;

@Getter
public enum BaseExceptionCode {
    SUCCESS("0", "success"),
    PARAM_ERROR("400", "param error"),
    SYSTEM_EXCEPTION("500", "system exception");

    private final String code;
    private final String message;

    BaseExceptionCode(String code, String message) {
        this.code = code;
        this.message = message;
    }
}
