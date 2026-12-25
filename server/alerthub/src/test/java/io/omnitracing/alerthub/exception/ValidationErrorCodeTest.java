package io.omnitracing.alerthub.exception;

import io.omnitracing.alerthub.config.exception.BusinessException;
import io.omnitracing.alerthub.util.AssertUtils;
import org.junit.Assert;
import org.junit.Test;

/**
 * Pins the user-visible validation message that used to come from the internal
 * {@code legacy internal BaseExceptionCode.PARAM_ERROR}.
 *
 * <p>The golden value was read from the runtime binary of {@code common-base:1.0.14-RELEASE}
 * (not the sources jar). It is written with unicode escapes so that a source-encoding
 * mismatch cannot make this test pass by accident. The literal {@code {0}} is part of the
 * original contract: callers only ever used {@code getMessage()}, never formatted it, so
 * the API has always returned the placeholder verbatim.
 */
public class ValidationErrorCodeTest {

    private static final String ORIGINAL_PARAM_ERROR_MESSAGE =
            "\u53c2\u6570\u6821\u9a8c\u5931\u8d25\u3010{0}\u3011";

    @Test
    public void paramErrorMessageIsByteIdenticalToTheReplacedInternalEnum() {
        Assert.assertEquals(ORIGINAL_PARAM_ERROR_MESSAGE, ValidationErrorCode.PARAM_ERROR.getMessage());
    }

    @Test
    public void paramErrorCodeIsPreserved() {
        Assert.assertEquals("10001", ValidationErrorCode.PARAM_ERROR.getCode());
    }

    @Test
    public void assertUtilsSurfacesTheMessageUnchanged() {
        try {
            AssertUtils.isNotNull(null, ValidationErrorCode.PARAM_ERROR.getMessage());
            Assert.fail("expected BusinessException");
        } catch (BusinessException e) {
            Assert.assertEquals(ORIGINAL_PARAM_ERROR_MESSAGE, e.getMessage());
        }
    }
}
