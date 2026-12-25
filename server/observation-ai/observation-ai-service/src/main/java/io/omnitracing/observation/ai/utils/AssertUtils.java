package io.omnitracing.observation.ai.utils;

import io.omnitracing.common.base.exception.BaseExceptionCode;
import io.omnitracing.common.base.exception.BusinessException;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import java.util.Collection;

/**
 * 断言工具类
 * Created by charles on 2021/2/24.
 */
public class AssertUtils {


    private AssertUtils() {
        throw new IllegalStateException("Utility class");
    }

    /**
     * 断言非空
     *
     * @param obj
     * @param message
     */
    public static void notNull(Object obj, String message) {
        if (null == obj) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), message);
        }
    }


    /**
     * 断言非空字符
     *
     * @param str
     * @param message
     */
    public static void notBlank(String str, String message) {
        if (StringUtils.isBlank(str)) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), message);
        }
    }

    /**
     * 断言对象为空
     *
     * @param obj
     * @param message
     */
    public static void isNull(Object obj, String message) {
        if (null != obj) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), message);
        }
    }

    /**
     * 断言布尔为true
     *
     * @param flag
     * @param message
     */
    public static void isTrue(Boolean flag, String message) {
        if (null == flag || !flag) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), message);
        }
    }

    /**
     * 断言布尔值为true
     *
     * @param flag
     * @param message
     */
    public static void isTrue(boolean flag, String message) {
        if (!flag) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), message);
        }
    }

    /**
     * 布尔为false
     *
     * @param flag
     * @param message
     */
    public static void isFalse(boolean flag, String message) {
        if (flag) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), message);
        }
    }

    /**
     * 集合不为空
     *
     * @param coll
     * @param message
     */
    public static void isNotEmpty(Collection coll, String message) {
        if (CollectionUtils.isEmpty(coll)) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), message);
        }
    }

}
