package io.omnitracing.observation.core.semantic.metric.parser;

import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.common.enums.ErrorCode;
import io.omnitracing.observation.core.model.metric.LabelFilter;
import io.omnitracing.observation.core.model.metric.MetricGroup;
import io.omnitracing.observation.core.model.metric.MetricRegistry;
import io.omnitracing.observation.core.model.metric.SubQueryMetric;
import io.omnitracing.observation.core.utils.JsonUtils;
import org.apache.logging.log4j.util.Strings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @create 2025/10/15 19:32
 * @description 复合指标解析转换为promql
 */
public class ComplexMetricPromqlParser extends MetricPromQlParser{

    private List<SubQueryMetric> subQueryMetrics = new ArrayList<>();

    public ComplexMetricPromqlParser(MetricGroup metricGroup, List<LabelFilter> labelFilters, String interval, Long metricId, List<String> groupByList, String env) {
        super(metricGroup, labelFilters, interval, metricId, groupByList,env);
        if (Strings.isNotEmpty(metricRegistry.getSubQueryMetrics())) {
           this.subQueryMetrics = JsonUtils.toList(metricRegistry.getSubQueryMetrics(), SubQueryMetric.class);
        }
    }

    @Override
    public String parser() {
        // 提取四则运算中涉及的操作数变量
        ExpressionVariable expressionVariable = extractVariables(this.metricRegistry.getCompositeMetricExpression());

        // 构造增强指标对应的ql
        Map<String, String> operandVarPromqlMap = new HashMap<>();
        for (int i = 0; i < subQueryMetrics.size(); i++) {
            MetricRegistry metricRegistry = this.metricGroup.getMetricById(subQueryMetrics.get(i).getMetricId());
            if (Objects.isNull(metricRegistry)){
                throw new BusinessException(ErrorCode.METRIC_GROUP_ERROR.getCode(), "cannot find metricRegistry by id {}", subQueryMetrics.get(i).getMetricId());
            }
            SimpleMetricPromQlParser parser = getSimpleMetricPromQlParser(metricRegistry.getId());
            parser.setExtraLabelFilter(subQueryMetrics.get(i).getLabelFilters());
            operandVarPromqlMap.put(String.format("$%d", i), parser.parser());
        }

        // 构建表达式中简单指标变量ql
        for (Long metricId : expressionVariable.getVariableMetricId()) {
            MetricRegistry metricRegistry = this.metricGroup.getMetricById(metricId);
            if (Objects.isNull(metricRegistry)){
                continue;
            }
            SimpleMetricPromQlParser parser = getSimpleMetricPromQlParser(metricRegistry.getId());
            operandVarPromqlMap.put(String.format("$m%d", metricId), parser.parser());
        }

        // 替换表达式中的变量
        return replaceVariablesGetPromql(operandVarPromqlMap);
    }

    /**
     * 提取四则运算中的操作数，操作数有两类
     * 1 是$接数字 如  $0
     * 2 是$接m{id} 如 $m1
     * @param expression 表达式
     * @return 返回表达式
     */
    private ExpressionVariable extractVariables(String expression) {
//        String pattern = "\\$(?:[1-9]\\d*|0|[a-zA-Z\\u4e00-\\u9fa5][a-zA-Z0-9_\\u4e00-\\u9fa5]*)";
        String pattern = "\\$(?:0|[1-9]\\d*|m[1-9]\\d*)";

        Pattern p = Pattern.compile(pattern);
        Matcher m = p.matcher(expression);

        ExpressionVariable expressionVariable = new ExpressionVariable();
        while (m.find()) {
            String variable = m.group().substring(1);
            if (isNumeric(variable)){
                expressionVariable.getSubQueryMetricIndex().add(Integer.parseInt(variable));
            }else{
                expressionVariable.getVariableMetricId().add(Long.parseLong(variable.substring(1)));
            }
        }

        return expressionVariable;
    }

    /**
     * 替换表达式中的变量为对应指标ql
     * @param operandVarPromqlMap 变量对应指标ql map
     * @return 返回表达式promql
     */
    private String replaceVariablesGetPromql(Map<String, String> operandVarPromqlMap){
        String expressionPromQl = this.metricRegistry.getCompositeMetricExpression();
        for (String variable : operandVarPromqlMap.keySet()) {
            expressionPromQl = expressionPromQl.replace(variable, operandVarPromqlMap.get(variable));
        }
        return expressionPromQl;
    }

    private SimpleMetricPromQlParser getSimpleMetricPromQlParser(long metricId) {
        return new SimpleMetricPromQlParser(this.metricGroup, this.queryFilters, this.interval, metricId, this.groupByList, this.env);
    }

    public static boolean isNumeric(String str) {
        if (str == null || str.isEmpty()) return false;
        return str.matches("\\d+");
    }
}
