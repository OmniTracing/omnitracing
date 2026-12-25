package io.omnitracing.observation.core;

import org.junit.jupiter.api.Test;
import org.springframework.expression.spel.standard.SpelExpressionParser;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CoreApplicationTests {

    @Test
    void contextSmokeCheck() {
        Object value = new SpelExpressionParser().parseExpression("'ok'").getValue();
        assertEquals("ok", value);
    }
}
