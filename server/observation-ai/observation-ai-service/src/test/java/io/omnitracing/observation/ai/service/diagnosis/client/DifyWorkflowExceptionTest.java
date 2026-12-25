package io.omnitracing.observation.ai.service.diagnosis.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DifyWorkflowExceptionTest {

    @Test
    void retainsResponseBodyForLocalDiagnosticsWithoutAddingItToMessage() {
        String responseBody = "{\"code\":\"invalid_param\",\"message\":\"rawReport is required\"}";

        DifyWorkflowException exception = new DifyWorkflowException(
                "workflow http error: status=400", responseBody);

        assertEquals(responseBody, exception.getResponseBody());
        assertFalse(exception.getMessage().contains(responseBody));
    }
}
