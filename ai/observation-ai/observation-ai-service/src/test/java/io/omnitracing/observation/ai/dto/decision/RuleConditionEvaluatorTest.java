package io.omnitracing.observation.ai.dto.decision;

import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.service.impl.RuleFieldCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleConditionEvaluatorTest {

    private RuleConditionEvaluator evaluator;

    @BeforeEach
    void setUp() {
        evaluator = new RuleConditionEvaluator();
        ReflectionTestUtils.setField(evaluator, "fieldCatalog", new RuleFieldCatalog());
    }

    @Test
    void missingFieldDoesNotMatch() {
        IncidentAnalysisDTO incident = new IncidentAnalysisDTO();
        incident.setIncidentId("INC-001");

        ConditionGroup group = group("severity", "IN", "critical");

        assertFalse(evaluator.matches(group, incident));
    }

    @Test
    void numberFieldUsesNumericComparison() {
        IncidentAnalysisDTO incident = new IncidentAnalysisDTO();
        incident.setEventTime(10L);

        ConditionGroup group = group("eventTime", "GREATER_THAN", "2");

        assertTrue(evaluator.matches(group, incident));
    }

    @Test
    void incidentMapContainsCanonicalFieldsWithoutLegacyAliases() {
        IncidentAnalysisDTO incident = IncidentAnalysisDTO.builder()
                .incidentId("INC-001")
                .title("数据库告警")
                .severity("critical")
                .description("连接数超过阈值")
                .eventTime(100L)
                .groupId(1001L)
                .groupName("数据库组")
                .labels(Collections.singletonMap("env", "prod"))
                .build();

        Map<String, String> data = RuleConditionEvaluator.toFlatMap(incident);

        assertEquals("INC-001", data.get("incidentId"));
        assertEquals("数据库告警", data.get("title"));
        assertEquals("critical", data.get("severity"));
        assertEquals("连接数超过阈值", data.get("description"));
        assertEquals("100", data.get("eventTime"));
        assertEquals("1001", data.get("groupId"));
        assertEquals("数据库组", data.get("groupName"));
        assertEquals("prod", data.get("labels.env"));
        assertFalse(data.containsKey("summary"));
        assertFalse(data.containsKey("alertTime"));
    }

    @Test
    void groupIdUsesMembershipOperators() {
        IncidentAnalysisDTO incident = new IncidentAnalysisDTO();
        incident.setGroupId(1001L);

        assertTrue(evaluator.matches(group("groupId", "IN", "1001", "1002"), incident));
        assertTrue(evaluator.matches(group("groupId", "NOT_IN", "2001", "2002"), incident));
    }

    private ConditionGroup group(String key, String operator, String... values) {
        MatchCondition condition = MatchCondition.builder()
                .key(key)
                .oper(operator)
                .vals(Arrays.asList(values))
                .build();
        return ConditionGroup.builder()
                .logicOp(LogicOp.AND)
                .conditions(Collections.singletonList(condition))
                .build();
    }
}
