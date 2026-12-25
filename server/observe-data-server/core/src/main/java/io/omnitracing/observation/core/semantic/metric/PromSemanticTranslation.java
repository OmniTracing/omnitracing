package io.omnitracing.observation.core.semantic.metric;

import io.omnitracing.observation.core.common.enums.AlertRuleOperator;
import io.omnitracing.observation.core.model.metric.LabelFilter;
import io.omnitracing.observation.core.model.metric.MetricAlertPromQLRes;
import io.omnitracing.observation.core.model.metric.MetricAlertRuleCondition;
import io.omnitracing.observation.core.model.metric.MetricGroup;
import io.omnitracing.observation.core.model.metric.MetricRegistry;
import io.omnitracing.observation.core.semantic.metric.parser.MetricPromQlParser;
import io.omnitracing.observation.core.web.request.MetricAlertRuleReq;
import org.apache.logging.log4j.util.Strings;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * @create 2025/10/14 16:01
 * @description TODO
 */
@Component
public class PromSemanticTranslation implements SemanticTranslation {

    @Override
    public String translation(MetricGroup metricGroup, long metricId, List<LabelFilter> labelFilters, String interval, List<String> groupBy, String env) {
        return MetricPromQlParser.NewMetricPromQlParser(metricGroup, labelFilters, interval, metricId, groupBy, env).parser();
    }

    @Override
    public MetricAlertPromQLRes translationAlertRule(MetricGroup metricGroup,MetricAlertRuleReq req) {
        MetricAlertPromQLRes metricAlertPromQLRes = new MetricAlertPromQLRes();

        // 主要指标 放最前面
        req.getMetricAlertRuleConditions().sort(Comparator.comparingInt(MetricAlertRuleCondition::getMainMetric).reversed());

        // 将涉及的指标转化为对应的ql
        List<String> conditionQl = new ArrayList<>();
        for (MetricAlertRuleCondition condition : req.getMetricAlertRuleConditions()) {
            String interval = getTimeRangeInterval(condition.getTimeRange(), condition.getTimeRangeUnit());

            condition.setMetricName(
                    Optional.ofNullable(metricGroup.getMetricById(condition.getMetricRegistryId())).map(MetricRegistry::getMetricAlias).orElse(""));

            // 获取指标基本prom ql
            String baseMetricQl = this.translation(metricGroup,condition.getMetricRegistryId(),req.getLabelFilters(),interval,req.getGroups(),"");
            condition.setBaseMetricQl(baseMetricQl);

            // 根据触发条件计算操作转化prom ql 如环比这种需要特殊计算的触发条件
            String operatorExpressQl = buildOperatorExpressQl(condition.getRuleOperator(), baseMetricQl, interval);
            condition.setOperatorExpressQl(operatorExpressQl);

            // 加上触发阈值，成为完整告警prom ql
            String alertExpressQl = buildAlertExpressQl(operatorExpressQl, condition.getRuleOperator(), condition.getTriggerValue());
            condition.setAlertExpressQl(alertExpressQl);

            conditionQl.add(alertExpressQl);
        }

        // and 多个条件
        metricAlertPromQLRes.setWholeAlertQl(String.join(" and ", conditionQl));
        metricAlertPromQLRes.setMetricAlertRuleConditions(req.getMetricAlertRuleConditions());
        return metricAlertPromQLRes;
    }

    /**
     * 根据告警触发条件进一步改造ql，目前主要应用环比条件
     */
    private String buildOperatorExpressQl(AlertRuleOperator operator, String baseMetricQl, String interval){
        switch (operator){
            case MomWave:
                return String.format(AlertRuleOperator.MomWaveFormat, baseMetricQl, baseMetricQl, interval);
            case MomUp:
                return String.format(AlertRuleOperator.MomUpFormat, baseMetricQl, baseMetricQl, interval);
            case MomDown:
                return String.format(AlertRuleOperator.MomDownFormat, baseMetricQl, baseMetricQl, interval);
            default:
                return baseMetricQl;
        }
    }

    private String buildAlertExpressQl(String ql, AlertRuleOperator op, String triggerValue){
        switch (op){
            case MomWave:
            case MomDown:
            case MomUp:
                return String.format(AlertRuleOperator.BaseOperatorFormat, ql, AlertRuleOperator.GTE.getOp(), triggerValue);
            default:
                return String.format(AlertRuleOperator.BaseOperatorFormat, ql , op.getOp(), triggerValue);
        }
    }


    private String getTimeRangeInterval(String range, String unit){
        if (Strings.isEmpty(range) || Strings.isEmpty(unit)) {
            return "60s";
        }
        return String.format("%s%s", range, unit);
    }
}
