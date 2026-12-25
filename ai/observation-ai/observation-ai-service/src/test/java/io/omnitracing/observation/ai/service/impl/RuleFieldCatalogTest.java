package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.dto.decision.MatchCondition;
import io.omnitracing.observation.ai.service.impl.RuleFieldCatalog.RuleFieldDescriptor;
import io.omnitracing.observation.ai.service.impl.RuleFieldCatalog.ValueType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleFieldCatalogTest {

    private final RuleFieldCatalog catalog = new RuleFieldCatalog();

    @Test
    void metadataContainsOnlyCanonicalIncidentFields() {
        List<String> keys = catalog.getMetadata().stream()
                .map(RuleFieldDescriptor::getKey)
                .collect(Collectors.toList());

        assertEquals(Arrays.asList(
                "incidentId", "title", "severity", "description",
                "eventTime", "groupId", "groupName", "labels.*"), keys);
    }

    @Test
    void groupIdUsesMultiValueStringMembershipOperators() {
        RuleFieldDescriptor groupId = catalog.getField("groupId");

        assertEquals(ValueType.STRING, groupId.getValueType());
        assertEquals(new HashSet<>(Arrays.asList("IN", "NOT_IN")),
                groupId.getAllowedOperators());
        assertEquals(1, groupId.getMinValues());
        assertTrue(groupId.isMultiple());
    }

    @Test
    void groupIdMatchesInAndNotInAsString() {
        Map<String, String> data = new HashMap<>();
        data.put("groupId", "1001");

        assertTrue(catalog.matches(data, condition("IN", "1001", "1002")));
        assertTrue(catalog.matches(data, condition("NOT_IN", "2001", "2002")));
        assertFalse(catalog.matches(data, condition("GREATER_THAN", "1000")));
    }

    private MatchCondition condition(String operator, String... values) {
        return MatchCondition.builder()
                .key("groupId")
                .oper(operator)
                .vals(Arrays.asList(values))
                .build();
    }
}
