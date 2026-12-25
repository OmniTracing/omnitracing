package io.omnitracing.observation.datacollector.web.util;

import io.omnitracing.common.base.exception.BaseExceptionCode;
import io.omnitracing.common.base.exception.BusinessException;
import org.springframework.util.StringUtils;

import java.util.Collection;

/**
 * 断言工具类
 */
public class AssertUtils {

    public static void isTrue(boolean var, String mes) {
        if (!var) {
            throw new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), mes);
        }
    }

    public static void isNotEmpty(Collection<?> collection, String mes) {
        if (null == collection || collection.isEmpty()) {
            throw new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), mes);
        }
    }

    public static void isNotNull(Object var, String mes) {
        if (null == var) {
            throw new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), mes);
        }
    }

    public static void isNotBlank(String var, String mes) {
        if (!StringUtils.hasLength(var)) {
            throw new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), mes);
        }
    }

    public static void greaterZero(Number number, String mes) {
        isNotNull(number, mes);
        isTrue(number.floatValue() > 0, mes);
    }
}
