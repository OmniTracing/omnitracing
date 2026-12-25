package io.omnitracing.observation.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import io.omnitracing.observation.ai.dto.decision.DiagnosisPolicy;
import io.omnitracing.observation.ai.dto.decision.PolicyType;
import io.omnitracing.observation.ai.entity.DiagnosisRulePO;
import io.omnitracing.observation.ai.mapper.DiagnosisRuleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DiagnosisPolicyServiceImplTest {

    private DiagnosisRuleMapper ruleMapper;
    private DiagnosisPolicyServiceImpl service;

    @BeforeEach
    void setUp() {
        ruleMapper = mock(DiagnosisRuleMapper.class);
        service = new DiagnosisPolicyServiceImpl();
        ReflectionTestUtils.setField(service, "ruleMapper", ruleMapper);
    }

    @Test
    void findEnabledRulesQueriesDatabaseOnEveryCall() {
        when(ruleMapper.selectList(any()))
                .thenReturn(Collections.singletonList(rulePo(1L, 10)))
                .thenReturn(Collections.singletonList(rulePo(2L, 20)));

        List<DiagnosisPolicy> first = service.findEnabledRules();
        List<DiagnosisPolicy> second = service.findEnabledRules();

        assertEquals(1L, first.get(0).getId());
        assertEquals(2L, second.get(0).getId());
        verify(ruleMapper, times(2)).selectList(any());
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void findEnabledRulesFiltersEnabledTriggerRulesInStableOrder() {
        when(ruleMapper.selectList(any())).thenReturn(Collections.emptyList());

        service.findEnabledRules();

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(ruleMapper).selectList(captor.capture());
        QueryWrapper wrapper = captor.getValue();
        String sql = wrapper.getSqlSegment().toLowerCase().replaceAll("\\s+", " ");
        assertTrue(sql.contains("policy_type"));
        assertTrue(sql.contains("enabled"));
        assertTrue(sql.contains("order by priority asc,id asc"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(PolicyType.TRIGGER_RULE.getCode()));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(1));
    }

    @Test
    void findEnabledRulesSkipsMalformedConditionJson() {
        DiagnosisRulePO malformed = rulePo(1L, 1);
        malformed.setConditions("{\"logicOp\":\"AND\",\"conditions\":[");
        DiagnosisRulePO missingConditions = rulePo(2L, 2);
        missingConditions.setConditions("{\"logicOp\":\"AND\"}");
        DiagnosisRulePO valid = rulePo(3L, 3);
        valid.setConditions("{\"logicOp\":\"AND\",\"conditions\":[]}");
        when(ruleMapper.selectList(any()))
                .thenReturn(java.util.Arrays.asList(malformed, missingConditions, valid));

        List<DiagnosisPolicy> rules = service.findEnabledRules();

        assertEquals(1, rules.size());
        assertEquals(3L, rules.get(0).getId());
        assertNotNull(rules.get(0).getConditionGroup().getConditions());
    }

    private DiagnosisRulePO rulePo(Long id, int priority) {
        DiagnosisRulePO po = new DiagnosisRulePO();
        po.setId(id);
        po.setPolicyType(PolicyType.TRIGGER_RULE.getCode());
        po.setName("rule-" + id);
        po.setEnabled(1);
        po.setPriority(priority);
        po.setAction("proceed");
        return po;
    }
}
