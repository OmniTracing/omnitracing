package io.omnitracing.observation.ai.mapper;

import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiIncidentAnalysisRecordMapperTest {

    @Test
    void saveWorkflowResultUsesCurrentSimplificationSummaryColumn() throws NoSuchMethodException {
        Method method = AiIncidentAnalysisRecordMapper.class.getMethod(
                "casUpdateWorkflowResult", String.class, String.class);
        String sql = String.join(" ", method.getAnnotation(Update.class).value());

        assertTrue(sql.contains("simplification_summary"));
        assertFalse(sql.contains("workflow_result"));
    }

    @Test
    void workflowPersistenceUsesNoDedicatedStateColumnsOrMapperMethods() {
        long dedicatedMethods = Arrays.stream(AiIncidentAnalysisRecordMapper.class.getDeclaredMethods())
                .filter(method -> !"casUpdateWorkflowResult".equals(method.getName()))
                .filter(method -> method.getName().toLowerCase().contains("workflow"))
                .count();

        assertEquals(0L, dedicatedMethods);
        assertThrows(NoSuchFieldException.class,
                () -> AiIncidentAnalysisRecord.class.getDeclaredField("workflowStatus"));
        assertThrows(NoSuchFieldException.class,
                () -> AiIncidentAnalysisRecord.class.getDeclaredField("workflowTaskId"));
    }

}
