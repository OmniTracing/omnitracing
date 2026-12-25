package io.omnitracing.observation.core.storage.metric;

import io.omnitracing.observation.core.common.enums.SourceType;
import io.omnitracing.observation.core.common.enums.TargetType;
import io.omnitracing.observation.core.common.enums.metric.LabelOperate;
import io.omnitracing.observation.core.config.ApplicationConfig;
import io.omnitracing.observation.core.model.metric.DataPoint;
import io.omnitracing.observation.core.model.metric.LabelFilter;
import io.omnitracing.observation.core.model.metric.PromMetricData;
import io.omnitracing.observation.core.model.metric.PromMetricResult;
import io.omnitracing.observation.core.remote.PrometheusFeignService;
import io.omnitracing.observation.core.utils.RedisUtil;
import io.omnitracing.observation.core.web.request.QueryMetricLabelValuesReq;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * @create 2025/10/13 15:36
 * @description 指标 prometheus数据源 查询能力
 */
@Service
@Slf4j
public class MetricPrometheusStorage implements MetricStorage{

    @Autowired
    private PrometheusFeignService prometheusFeignService;

    @Autowired
    private ApplicationConfig applicationConfig;

    @Autowired
    private RedisUtil redisUtil;

    public static String METRIC_NAME_LABEL_KEY = "__name__";

    public static String METRIC_NAME_CACHE_KEY_FORMAT = "metric_name_cache_%s_%s";

    public static String METRIC_LABEL_CACHE_KEY_FORMAT = "metric_label_cache_%s_%s";

    public final String LABEL_ENV_NAME = "service_namespace";

    public static Integer DEFAULT_QUERY_LIMIT = 500;

    @Override
    public Map<String, List<DataPoint>> query(String query, Long startTime, Long endTime, Integer step) {
        PromMetricData metricData = prometheusFeignService.queryRange(query, startTime, endTime, step);
        if (Objects.isNull(metricData)){
            log.error("query prometheus metric data error, return null");
            return Collections.emptyMap();
        }

        return promMetricDataToDataPointMap(metricData);
    }

    @Override
    public Map<String, List<DataPoint>> getSingleDataPoint(String query, Long time) {
        if (Objects.isNull(time)) {
            time = System.currentTimeMillis() / 1000;
        }

        PromMetricData metricData = prometheusFeignService.querySingleDatePoint(query, time);
        if (Objects.isNull(metricData)){
            log.error("query prometheus metric data point return null");
            return Collections.emptyMap();
        }
        return promMetricDataToDataPointMap(metricData);
    }

    @Override
    public List<String> queryMetricName(String targetId, String targetType, String source) {

        List<String> metricNames = redisUtil.getList(String.format(METRIC_NAME_CACHE_KEY_FORMAT, targetId, source), String.class);
        if (!CollectionUtils.isEmpty(metricNames)) {
            return metricNames;
        }

        List<LabelFilter> labelFilters = new ArrayList<>();
        // 系统指标，加上系统过滤
        if (SourceType.SYSTEM.name().equals(source)) {
            metricNames = prometheusFeignService.getALlMetricName();
            // 系统指标太多了，match了也还是会超，直接不带条件反而能快速查出来，然后在内存中过滤
            String systemMetricRegex = String.join( "|", applicationConfig.getMetricSystemNamePre());
            Pattern pattern = Pattern.compile(systemMetricRegex);
            metricNames = metricNames.parallelStream().filter(pattern.asPredicate()).collect(Collectors.toList());
        }else {
            // 自定义指标，筛选target，排除系统默认指标
            labelFilters.add(new LabelFilter(TargetType.getLabelKey(targetType), LabelOperate.EQ, targetId));
            labelFilters.add(new LabelFilter(METRIC_NAME_LABEL_KEY, LabelOperate.NRE, applicationConfig.getMetricSystemNamePre()));
            String match = labelFilters.stream().map(LabelFilter::toString).collect(Collectors.joining(",", "{", "}"));
            long now = System.currentTimeMillis() / 1000;
            metricNames = prometheusFeignService.queryLabelValues(match, METRIC_NAME_LABEL_KEY, now - 1, now, DEFAULT_QUERY_LIMIT);
        }

        // 加缓存
        redisUtil.set(String.format(METRIC_NAME_CACHE_KEY_FORMAT, targetId, source), metricNames, 1, TimeUnit.MINUTES);

        return metricNames;
    }

    @Override
    public List<String> queryMetricLabels(String targetId, String targetType, List<String> metricNames) {
        List<String> metricLabels = redisUtil.getList(String.format(METRIC_LABEL_CACHE_KEY_FORMAT, targetId, Strings.join(metricNames, '_')), String.class);
        if (!CollectionUtils.isEmpty(metricLabels)) {
            return metricLabels;
        }

        List<LabelFilter> labelFilters = new ArrayList<>();
        if (!Strings.isEmpty(targetId)){
            labelFilters.add(new LabelFilter(TargetType.getLabelKey(targetType), LabelOperate.EQ, targetId));
        }
        labelFilters.add(new LabelFilter(METRIC_NAME_LABEL_KEY, LabelOperate.RE, metricNames));

        String match = labelFilters.stream().map(LabelFilter::toString).collect(Collectors.joining(",", "{", "}"));
        long now = System.currentTimeMillis() / 1000;
        metricLabels = prometheusFeignService.queryMetricLabels(match, now - 1, now);


        //加缓存
        redisUtil.set(String.format(METRIC_LABEL_CACHE_KEY_FORMAT, targetId, Strings.join(metricNames, '_')), metricLabels, 1, TimeUnit.DAYS);

        return metricLabels;
    }

    @Override
    public Map<String, Set<String>> queryLabelValues(QueryMetricLabelValuesReq req, String targetType) {
        List<LabelFilter> labelFilters = new ArrayList<>();

        Map<String, Set<String>> labelValues = new HashMap<>();
        for (String label : req.getLabels()) {
            labelValues.put(label, new HashSet<>());
        }

        if (Strings.isNotEmpty(req.getTargetId())){
            labelFilters.add(new LabelFilter(TargetType.getLabelKey(targetType), LabelOperate.EQ, req.getTargetId()));
        }
        labelFilters.add(new LabelFilter(METRIC_NAME_LABEL_KEY, LabelOperate.RE, req.getMetricKeys()));

        if (Strings.isNotEmpty(req.getNamespace())){
            labelFilters.add(new LabelFilter(LABEL_ENV_NAME, LabelOperate.EQ, req.getNamespace()));
        }

        String match = labelFilters.stream().map(LabelFilter::toString).collect(Collectors.joining(",", "{", "}"));


        req.getLabels().stream().parallel().forEach(label -> {
            // todo 加缓存 从这个粒度去加
            List<String> values = prometheusFeignService.queryLabelValues(match, label, req.getStartTime(), req.getEndTime(), DEFAULT_QUERY_LIMIT);
            labelValues.put(label, new HashSet<>(values));
        });

        return labelValues;
    }


    private Map<String, List<DataPoint>> promMetricDataToDataPointMap(PromMetricData metricData){
        List<PromMetricResult> promMetricResultList =  metricData.getResult();
        if (CollectionUtils.isEmpty(promMetricResultList)) {
            return Collections.emptyMap();
        }

        try {
            Map<String, List<DataPoint>> dataPointMap = new HashMap<>();
            for (PromMetricResult result : promMetricResultList) {
                if (!CollectionUtils.isEmpty(result.getValues())) {
                    dataPointMap.put(
                            result.getMetricSeriesName(),
                            result.getValues().stream().map(this::metricDataToDataPoint).filter(Objects::nonNull).collect(Collectors.toList()));
                }else if (!CollectionUtils.isEmpty(result.getValue())){
                    DataPoint dataPoint = metricDataToDataPoint(result.getValue());
                    dataPointMap.put(
                            result.getMetricSeriesName(),
                            dataPoint == null ? Collections.emptyList() : Collections.singletonList(dataPoint));
                }else{
                    dataPointMap.put(result.getMetricSeriesName(), Collections.emptyList());
                }
            }
            return dataPointMap;
        }catch (Exception e){
            log.error("transition prometheus metric data to DataPoint exception, e:{}", e.getMessage());
        }
        return Collections.emptyMap();
    }

    private DataPoint metricDataToDataPoint(List<Object> objects){
        String rawValue = (String) objects.get(1);
        if ("+Inf".equals(rawValue) || "-Inf".equals(rawValue)) {
            return null;
        }
        DataPoint dataPoint = new DataPoint();
        dataPoint.setTimestamp(((Integer) objects.get(0)).longValue());
        double value;
        try {
            value = Double.parseDouble((String) objects.get(1));
        }catch (Exception e){
            log.error("metricDataToDataPoint string to double value exception, e:{}", e.getMessage());
            // 遇到异常数据点，比如inf等 直接返回空
            return null;
        }
        dataPoint.setValue(value);
        return dataPoint;
    }
}
