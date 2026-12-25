package io.omnitracing.observation.ai.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.observation.ai.mapper.AiIncidentAnalysisRecordMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Focused unit tests for {@link AiIncidentAnalysisRecordServiceImpl#saveWorkflowResult}.
 *
 * <p>Uses plain JUnit 5 + Mockito; no Spring context, no real DB.
 * The mapper is injected via reflection into the inherited {@code baseMapper} field.</p>
 */
class AiIncidentAnalysisRecordServiceImplTest {

    private AiIncidentAnalysisRecordMapper mapper;
    private AiIncidentAnalysisRecordServiceImpl service;

    @BeforeEach
    void setUp() throws Exception {
        mapper = mock(AiIncidentAnalysisRecordMapper.class);
        service = new AiIncidentAnalysisRecordServiceImpl();
        Field f = ServiceImpl.class.getDeclaredField("baseMapper");
        f.setAccessible(true);
        f.set(service, mapper);
    }

    // ===== delegates to mapper and returns affected count =====

    @Test
    void saveWorkflowResult_returnsAffectedRows_whenConditionsMet() {
        String conversationId = "conv-uuid-1";
        String json = "{\"conclusion\":\"root cause found\"}";
        when(mapper.casUpdateWorkflowResult(conversationId, json)).thenReturn(1);

        int affected = service.saveWorkflowResult(conversationId, json);

        assertEquals(1, affected);
        verify(mapper).casUpdateWorkflowResult(conversationId, json);
    }

    @Test
    void saveWorkflowResult_returnsZero_whenConditionsNotMet() {
        String conversationId = "conv-uuid-2";
        String json = "{\"conclusion\":\"retry\"}";
        when(mapper.casUpdateWorkflowResult(conversationId, json)).thenReturn(0);

        int affected = service.saveWorkflowResult(conversationId, json);

        assertEquals(0, affected, "should not overwrite when conditions not met");
        verify(mapper).casUpdateWorkflowResult(conversationId, json);
    }

    // ===== input validation =====

    @Test
    void saveWorkflowResult_throwsNpe_whenConversationIdNull() {
        assertThrows(NullPointerException.class,
                () -> service.saveWorkflowResult(null, "{}"));
        verify(mapper, never()).casUpdateWorkflowResult(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void saveWorkflowResult_throwsNpe_whenWorkflowResultNull() {
        assertThrows(NullPointerException.class,
                () -> service.saveWorkflowResult("conv-1", null));
        verify(mapper, never()).casUpdateWorkflowResult(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void saveWorkflowResult_throwsIae_whenWorkflowResultBlank() {
        assertThrows(IllegalArgumentException.class,
                () -> service.saveWorkflowResult("conv-1", "   "));
        verify(mapper, never()).casUpdateWorkflowResult(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }
}
