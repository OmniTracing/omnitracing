package io.omnitracing.observation.core.semantic.metric.parser;

import com.google.common.collect.Sets;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.common.enums.ErrorCode;
import io.omnitracing.observation.core.common.enums.SourceType;
import io.omnitracing.observation.core.common.enums.metric.LabelOperate;
import io.omnitracing.observation.core.model.metric.LabelFilter;
import io.omnitracing.observation.core.model.metric.MetricGroup;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.util.CollectionUtils;

import java.awt.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @create 2025/10/15 19:15
 * @description 简单指标解析转换为promql
 */
@Slf4j
public class SimpleMetricPromQlParser extends MetricPromQlParser {

    public SimpleMetricPromQlParser(MetricGroup metricGroup, List<LabelFilter> labelFilters, String interval,
                                    Long metricId, List<String> groupByList, String env) {
        super(metricGroup, labelFilters, interval, metricId, groupByList, env);
    }

    @Override
    public String parser(){
        // 构建基本指标ql
        buildBaseMetric();

        // 构建计算方式
        buildCalculateQl();

        // 构建聚合
        buildGroupBy();

        return this.promql;
    }

    /**
     * 返回指标基本形态 指标名{Label过滤条件}
     */
    private void buildBaseMetric(){
        this.promql = String.format("%s{%s}", this.metricRegistry.getMetricKey(), this.genLabelFilter());
    }

    /**
     * 组装指标查询label过滤条件, 包含基本查询条件，复合增强指标条件，自定义targetId和默认环境label
     * @return 返回label过滤字符串
     */
    private String genLabelFilter(){
        List<LabelFilter> labelFilters = new ArrayList<>();

        // 如环境、服务名
        if (!CollectionUtils.isEmpty(this.defaultFilters)){
            labelFilters.addAll(new ArrayList<>(this.defaultFilters));
        }

        // 过滤条件
        if (!CollectionUtils.isEmpty(this.queryFilters)){
            labelFilters.addAll(this.queryFilters.stream()
                            .filter(filter -> this.metricRegistry.getLabelKey().contains(filter.getLabelKey()))
                            .collect(Collectors.toList()));
        }

        // 增强运算中过的过滤条件
        if (!CollectionUtils.isEmpty(this.extraLabelFilter)){
            labelFilters.addAll(new ArrayList<>(extraLabelFilter));
        }

        labelFilters = this.labelFilterConform(labelFilters);

        List<String> labelFilterStrList = labelFilters.stream().map(LabelFilter::toString).collect(Collectors.toList());

        return String.join(",", labelFilterStrList);
    }

    /**
     * 根据计算方式来组装ql
     */
    private void buildCalculateQl(){
        switch (this.metricRegistry.getComputeType()){
            case RATE:
            case INCREASE:
                this.promql = String.format("%s(%s[%s])", this.metricRegistry.getComputeType().getName(), this.promql, this.interval);
                break;
            case QUANTILE:
                if (this.metricRegistry.getQuantileValue() >= 100.0 || this.metricRegistry.getQuantileValue() < 1.0){
                    throw new BusinessException(ErrorCode.METRIC_GROUP_ERROR.getCode(), "分位值错误,取值范围为[1,100)");
                }
                this.promql = String.format("histogram_quantile(%f, sum(rate(%s[%s])) %s)",
                        this.metricRegistry.getQuantileValue() / 100, this.promql, this.interval, this.getGroupLabelStr(Sets.newHashSet("le")));
                break;
            case ORIGIN:
                return;
            default:
                throw new BusinessException(ErrorCode.METRIC_COMPUTE_ERROR.getCode(), "指标计算类型不支持");
        }
    }

    /**
     * 根据聚合计算方式和聚合纬度来组装聚合计算
     */
    private void buildGroupBy(){
        // 有的计算不需要聚合，比如分位类型指标
        if (Objects.isNull(this.metricRegistry.getGroupType())){
            return;
        }

        switch (this.metricRegistry.getGroupType()){
            case SUM:
            case AVG:
            case MAX:
            case MIN:
            case COUNT:
                this.promql = String.format("%s(%s) %s", this.metricRegistry.getGroupType().getName(), this.promql, this.getGroupLabelStr(null ));
                break;
            default:
                throw new BusinessException(ErrorCode.METRIC_GROUP_ERROR.getCode(), "聚合类型不支持");
        }
    }

    /**
     * 聚合纬度,如果存在service_name label 默认根据该label聚合
     * 后续应该根据 指标组种类 定义每一种类型指标组默认的分组纬度了
     */
    private String getGroupLabelStr(Set<String> extraLabel){
        boolean containServiceName = this.metricRegistry.getLabelKey().contains(LABEL_SERVICE_NAME);
        Set<String> labelSet = new HashSet<>();
        // 包含有service_name label的默认会按该label聚合 并且是自定义指标的
        if (containServiceName && this.metricRegistry.getSource() == SourceType.CUSTOM){
            labelSet.add(LABEL_SERVICE_NAME);
        }

        if (!CollectionUtils.isEmpty(this.groupByList)){
            labelSet.addAll(groupByList);
        }

        if (!CollectionUtils.isEmpty(extraLabel)) {
            labelSet.addAll(extraLabel);
        }

        if (CollectionUtils.isEmpty(labelSet)) {
            return "";
        }

        return String.format("by (%s)", String.join(",", labelSet));
    }

    /**
     * 需要整合过滤条件，将重复key的条件放在一起,单个精确匹配的不改变操作符
     * @param labelFilters 拿到的所有过滤条件
     * @return 整合后的过滤条件列表
     */
    private List<LabelFilter> labelFilterConform(List<LabelFilter> labelFilters){
        if (CollectionUtils.isEmpty(labelFilters)){
            return labelFilters;
        }
        Map<String, List<LabelFilter>> labelFilterMap = labelFilters.stream()
                .collect(Collectors.groupingBy(LabelFilter::getLabelKey));
        List<LabelFilter> result = new ArrayList<>();
        labelFilterMap.forEach((labelKey, labelFilterList) -> {
            // 只有一个过滤条件，保留原始op（前提是不是汇总）
            if (labelFilterList.size() == 1) {
                LabelFilter single = labelFilterList.get(0);
                if (LabelOperate.EQA.equals(single.getOp())) {
                    return;
                }
                result.add(single);
                return;
            }

            // 多个过滤条件走合并逻辑
            LabelFilter reFilter = new LabelFilter(labelKey, LabelOperate.RE);
            LabelFilter nreFilter = new LabelFilter(labelKey, LabelOperate.NRE);
            LabelFilter existsFilter = null;
            LabelFilter nexistsFilter = null;
            for (LabelFilter labelFilter : labelFilterList) {
                if (LabelOperate.EQ.equals(labelFilter.getOp()) || LabelOperate.RE.equals(labelFilter.getOp())) {
                    reFilter.getValues().addAll(labelFilter.getValues());
                    continue;
                }
                if (LabelOperate.NEQ.equals(labelFilter.getOp()) || LabelOperate.NRE.equals(labelFilter.getOp())) {
                    nreFilter.getValues().addAll(labelFilter.getValues());
                    continue;
                }
                // 汇总, 不对该label进行过滤
                if (LabelOperate.EQA.equals(labelFilter.getOp())) {
                    return;
                }
                // EXISTS/NEXISTS 直接保留，不参与合并，与其他条件AND组合自然生效
                if (LabelOperate.EXISTS.equals(labelFilter.getOp())) {
                    existsFilter = labelFilter;
                    continue;
                }
                if (LabelOperate.NEXISTS.equals(labelFilter.getOp())) {
                    nexistsFilter = labelFilter;
                    continue;
                }
            }
            if (existsFilter != null) {
                result.add(existsFilter);
            }
            if (nexistsFilter != null) {
                result.add(nexistsFilter);
            }
            if (!CollectionUtils.isEmpty(reFilter.getValues())){
                result.add(reFilter);
            }
            if (!CollectionUtils.isEmpty(nreFilter.getValues())){
                result.add(nreFilter);
            }

        });
        return result;

    }
}
