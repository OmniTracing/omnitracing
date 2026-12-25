package io.omnitracing.observation.ai.dto.decision;

import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.service.ConditionEvaluator;
import io.omnitracing.observation.ai.service.impl.RuleFieldCatalog;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 诊断触发规则条件求值器。 */
@Component
public class RuleConditionEvaluator implements ConditionEvaluator {

    @Resource
    private RuleFieldCatalog fieldCatalog;

    @Override
    public boolean matches(ConditionGroup group, IncidentAnalysisDTO incidentAnalysisDTO) {
        if (group == null || incidentAnalysisDTO == null) {
            return false;
        }
        List<MatchCondition> conditions = group.getConditions();
        if (conditions == null || conditions.isEmpty()) {
            // 空条件组:AND 视为 true(恒真),OR 视为 false(恒假)
            return group.getLogicOp() == LogicOp.AND;
        }
        LogicOp logicOp = group.getLogicOp() == null ? LogicOp.AND : group.getLogicOp();
        Map<String, String> dataMap = toFlatMap(incidentAnalysisDTO);
        if (logicOp == LogicOp.AND) {
            for (MatchCondition condition : conditions) {
                if (!fieldCatalog.matches(dataMap, condition)) {
                    return false;
                }
            }
            return true;
        }
        // OR:任一条件满足即 true
        for (MatchCondition condition : conditions) {
            if (fieldCatalog.matches(dataMap, condition)) {
                return true;
            }
        }
        return false;
    }

    /** 将诊断参数转换为规则匹配数据，labels 使用 {@code labels.<key>}。 */
    public static Map<String, String> toFlatMap(IncidentAnalysisDTO dto) {
        Map<String, String> map = new HashMap<>();
        putIfNotNull(map, "incidentId", dto.getIncidentId());
        putIfNotNull(map, "description", dto.getDescription());
        putIfNotNull(map, "title", dto.getTitle());
        putIfNotNull(map, "severity", dto.getSeverity());
        putIfNotNull(map, "groupName", dto.getGroupName());
        if (dto.getGroupId() != null) {
            map.put("groupId", String.valueOf(dto.getGroupId()));
        }
        if (dto.getEventTime() != null) {
            map.put("eventTime", String.valueOf(dto.getEventTime()));
        }
        if (dto.getLabels() != null) {
            for (Map.Entry<String, String> e : dto.getLabels().entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    map.put("labels." + e.getKey(), String.valueOf(e.getValue()));
                }
            }
        }
        return map;
    }

    private static void putIfNotNull(Map<String, String> map, String key, String value) {
        if (value != null) {
            map.put(key, value);
        }
    }

}
