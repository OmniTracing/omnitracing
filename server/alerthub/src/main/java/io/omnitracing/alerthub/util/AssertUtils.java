package io.omnitracing.alerthub.util;

import io.omnitracing.alerthub.config.exception.BusinessException;
import org.springframework.util.StringUtils;
import javax.validation.ValidationException;
import java.util.Collection;

public class AssertUtils {

    public static void isTrue(boolean var, String mes) throws ValidationException {
        if (!var) {
            throw new BusinessException(mes);
        }
    }

    public static void isNotEmpty(Collection collection, String mes) throws ValidationException {
        if (null == collection || collection.isEmpty()) {
            throw new BusinessException(mes);
        }
    }

    public static void isNotNull(Object var, String mes) throws ValidationException {
        if (null == var) {
            throw new BusinessException(mes);
        }
    }

    public static void isNotBlank(String var, String mes) throws ValidationException {
        if (!StringUtils.hasLength(var)) {
            throw new BusinessException(mes);
        }
    }

    public static void greaterZero(Number number, String mes) throws ValidationException {
        isNotNull(number, mes);
        isTrue(number.floatValue() > 0, mes);
    }
}