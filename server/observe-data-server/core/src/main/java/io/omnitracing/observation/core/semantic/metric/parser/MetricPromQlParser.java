package io.omnitracing.observation.core.semantic.metric.parser;

import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.common.enums.ErrorCode;
import io.omnitracing.observation.core.common.enums.TargetType;
import io.omnitracing.observation.core.common.enums.metric.LabelOperate;
import io.omnitracing.observation.core.model.metric.LabelFilter;
import io.omnitracing.observation.core.model.metric.MetricGroup;
import io.omnitracing.observation.core.model.metric.MetricRegistry;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * @create 2025/10/15 10:29
 * @description TODO
 */
@Slf4j
@Data
public abstract class MetricPromQlParser {

    protected MetricGroup metricGroup;

    protected List<LabelFilter> queryFilters;

    protected List<LabelFilter> defaultFilters;

    protected String interval;

    protected Long metricId;

    protected MetricRegistry metricRegistry;

    protected String env;

    protected List<String> groupByList;

    protected final String LABEL_ENV_NAME = "service_namespace";

    protected final String LABEL_SERVICE_NAME = "service_name";

    protected String promql = "";

    @Setter
    @Getter
    // 额外的label过滤，比如复合指标增强运算中的label过滤
    protected List<LabelFilter> extraLabelFilter;

    public MetricPromQlParser(MetricGroup metricGroup, List<LabelFilter> labelFilters, String interval, Long metricId, List<String> groupByList, String env) {
        this.metricGroup = metricGroup;
        this.queryFilters = labelFilters;
        this.interval = interval;
        this.metricId = metricId;
        this.groupByList = groupByList;
        this.env = env;

        if (Objects.isNull(metricGroup)) {
            throw new BusinessException(ErrorCode.METRIC_GROUP_ERROR.getCode(), "metric group is null");
        }

        this.metricRegistry = this.metricGroup.getMetricById(metricId);
        if (Objects.isNull(this.metricRegistry)) {
            throw new BusinessException(ErrorCode.METRIC_GROUP_ERROR.getCode(), "cannot find metricRegistry by id {}");
        }

        defaultFilters = new ArrayList<>();
        if (Strings.isNotEmpty(env)) {
            defaultFilters.add(new LabelFilter(LABEL_ENV_NAME, LabelOperate.EQ, env));
        }

        if (Strings.isNotEmpty(metricGroup.getTargetId()) && !metricGroup.getTargetIds().contains(metricGroup.getTargetId())){
            metricGroup.getTargetIds().add(metricGroup.getTargetId());
        }

        if (!CollectionUtils.isEmpty(metricGroup.getTargetIds())) {
            defaultFilters.add(
                    new LabelFilter(TargetType.getLabelKey(metricGroup.getTargetType()), LabelOperate.RE, metricGroup.getTargetIds())
            );
        }
    }

    /**
     * 解析获取promQl
     * @return 返回promql
     */
    public abstract String parser();

    /**
     * 获取metric ql parser
     * @return MetricPromQlParser
     */
    public static MetricPromQlParser NewMetricPromQlParser(MetricGroup metricGroup, List<LabelFilter> labelFilters, String interval,
                                                           Long metricId, List<String> groupByList, String env){
        MetricRegistry metricRegistry = metricGroup.getMetricById(metricId);
        MetricPromQlParser metricPromQlParser;

        switch (metricRegistry.getMetricType()) {
            case SIMPLE:
                metricPromQlParser = new SimpleMetricPromQlParser(metricGroup, labelFilters, interval, metricId, groupByList, env);
                break;
            case COMPLEX:
                metricPromQlParser = new ComplexMetricPromqlParser(metricGroup, labelFilters, interval, metricId, groupByList, env);
                break;
            default:
                throw new BusinessException(ErrorCode.METRIC_TYPE_ERROR.getCode(), "metric type error");
        }
        return metricPromQlParser;
    }
}
