package io.omnitracing.observation.core.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import io.omnitracing.observation.core.common.base.BaseExceptionCode;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.common.base.BaseResponse;
import io.omnitracing.observation.core.common.enums.EnvEnums;
import io.omnitracing.observation.core.common.enums.ErrorCode;
import io.omnitracing.observation.core.common.enums.SourceType;
import io.omnitracing.observation.core.config.ApplicationConfig;
import io.omnitracing.observation.core.mapper.ObTargetMapper;
import io.omnitracing.observation.core.model.ObTarget;
import io.omnitracing.observation.core.model.metric.DataPoint;
import io.omnitracing.observation.core.model.metric.MetricAlertPromQLRes;
import io.omnitracing.observation.core.model.metric.MetricAlertRuleCondition;
import io.omnitracing.observation.core.model.metric.MetricGroup;
import io.omnitracing.observation.core.model.metric.MetricRegistry;
import io.omnitracing.observation.core.semantic.metric.SemanticTranslation;
import io.omnitracing.observation.core.service.MetricMetaService;
import io.omnitracing.observation.core.service.MetricQueryFunction;
import io.omnitracing.observation.core.service.ObTargetService;
import io.omnitracing.observation.core.service.QueryMetricDataService;
import io.omnitracing.observation.core.storage.metric.MetricStorage;
import io.omnitracing.observation.core.utils.DataUtils;
import io.omnitracing.observation.core.utils.RedisUtil;
import io.omnitracing.observation.core.web.request.MetricAlertRuleReq;
import io.omnitracing.observation.core.web.request.QueryAlertRuleMetricDataReq;
import io.omnitracing.observation.core.web.request.QueryMetricDataReq;
import io.omnitracing.observation.core.web.request.QueryMetricLabelValuesReq;
import io.omnitracing.observation.core.web.response.MetricSeriesDto;
import io.omnitracing.observation.core.web.response.QueryMetricDataResp;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static io.omnitracing.observation.core.common.enums.IntervalEnums.FIVE_MINUTE;
import static io.omnitracing.observation.core.common.enums.IntervalEnums.ONE_MINUTE;
import static io.omnitracing.observation.core.common.enums.IntervalEnums.SIXTY_MINUTE;
import static io.omnitracing.observation.core.common.enums.IntervalEnums.TEN_MINUTE;
import static io.omnitracing.observation.core.common.enums.IntervalEnums.THIRTY_MINUTE;
import static io.omnitracing.observation.core.common.enums.IntervalEnums.TWO_MINUTE;

/**
 * @create 2025/10/16 19:45
 * @description TODO
 */
@Service
@Slf4j
public class QueryMetricDataServiceImpl implements QueryMetricDataService {
    @Autowired
    private SemanticTranslation semanticTranslation;

    @Autowired
    private MetricStorage metricStorage;

    @Autowired
    private ApplicationConfig applicationConfig;

    @Autowired
    private MetricMetaService metricMetaService;

    @Autowired
    private ObTargetMapper obTargetMapper;

    @Autowired
    private QueryMetricDataService queryMetricDataService;

    @Autowired
    private ObTargetService obTargetService;

    @Autowired
    private RedisUtil redisUtil;

    /**
     * 图表默认查询数据间隔
     */
    public static Integer CHART_DEFAULT_STEP = 60;

    /**
     * 图表最大数据点数量
     * Configurable via application properties / environment variables
     */
    public static Integer CHART_MAX_DATA_POINT_NUM = 30000;

    public static Integer DEFAULT_STEP = 120;

    @Override
    public BaseResponse<QueryMetricDataResp> queryMetricData(QueryMetricDataReq req) {
        req.verifyParam();

        int step = DataUtils.calcStep(req.getStep(), CHART_MAX_DATA_POINT_NUM, req.getStartTime(), req.getEndTime());

        QueryMetricDataResp queryMetricDataResp = translateAndExecuteQuery(
                req, step, (ql, request, s)-> metricStorage.query(ql, request.getStartTime(), request.getEndTime(), s));

        return BaseResponse.build(queryMetricDataResp);
    }

    @Override
    public BaseResponse<String> genMetricPromQl(QueryMetricDataReq req) {
        MetricGroup metricGroup = metricMetaService.getMetricGroupById(req.getMetricGroupId());
        if (Objects.isNull(metricGroup)) {
            throw new BusinessException(ErrorCode.METRIC_GROUP_ERROR.getCode(), "metric group not found");
        }

        if (Objects.isNull(metricGroup.getMetricById(req.getMetricId()))) {
            throw new BusinessException(ErrorCode.METRIC_GROUP_ERROR.getCode(), "metric not found");
        }

        int step = DataUtils.calcStep(req.getStep(), CHART_MAX_DATA_POINT_NUM, req.getStartTime(), req.getEndTime());

        String queryQL = semanticTranslation.translation(
                metricGroup,
                req.getMetricId(),
                req.getLabelFilters(),
                calcIntervalStr(step),
                req.getGroupBy(),
                req.getNamespace()
        );
        return BaseResponse.build(queryQL);
    }

    @Override
    public BaseResponse<QueryMetricDataResp> queryMetricSingleData(QueryMetricDataReq req){
        if (Objects.isNull(req.getMetricGroupId())) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "metric group id null");
        }

        if (Objects.isNull(req.getMetricId())){
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "metric id null");
        }

        if (Objects.isNull(req.getTime())) {
            req.setTime(System.currentTimeMillis() / 1000);
        }

        QueryMetricDataResp queryMetricDataResp = translateAndExecuteQuery(
                req, DEFAULT_STEP, (ql, request, s)-> metricStorage.getSingleDataPoint(ql, req.getTime()));

        return BaseResponse.build(queryMetricDataResp);
    }

    @Override
    public BaseResponse<QueryMetricDataResp> queryMetricData(String ql, Long startTime, Long endTime, Integer step) {
        if (Objects.isNull(startTime) || Objects.isNull(endTime)) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "start time or end time is null");
        }
        if (Strings.isEmpty(ql)){
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "ql is null");
        }
        if (Objects.isNull(step) || step <= 0){
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "step is invalid");
        }
        step = DataUtils.calcStep(step, CHART_MAX_DATA_POINT_NUM, startTime, endTime);

        QueryMetricDataResp response = new QueryMetricDataResp();
        response.setStartTime(startTime);
        response.setEndTime(endTime);
        response.setStep(step);

        Map<String, List<DataPoint>> promMetricData = metricStorage.query(ql, startTime, endTime, step);
        if (CollectionUtils.isEmpty(promMetricData)) {
            response.setMetricSeries(Collections.emptyList());
            return BaseResponse.build(response);
        }

        List<MetricSeriesDto> metricSeries =
                promMetricData.keySet().stream().map(key -> datePointToSeries(key, promMetricData.get(key))).collect(Collectors.toList());

        response.setMetricSeries(metricSeries);
        return BaseResponse.build(response);
    }

    public BaseResponse<QueryMetricDataResp> queryMetricSingleData(String ql, Long time){
        if (Strings.isEmpty(ql)){
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "ql is null");
        }

        if (Objects.isNull(time)) {
            time = System.currentTimeMillis() / 1000;
        }

        QueryMetricDataResp response = new QueryMetricDataResp();
        response.setStartTime(time);
        response.setEndTime(time);
        response.setStep(0);
        Map<String, List<DataPoint>> promMetricData = metricStorage.getSingleDataPoint(ql,time);
        if (CollectionUtils.isEmpty(promMetricData)) {
            response.setMetricSeries(Collections.emptyList());
            return BaseResponse.build(response);
        }

        List<MetricSeriesDto> metricSeries =
                promMetricData.keySet().stream().map(key -> datePointToSeries(key, promMetricData.get(key))).collect(Collectors.toList());
        response.setMetricSeries(metricSeries);

        return BaseResponse.build(response);
    }

    private QueryMetricDataResp translateAndExecuteQuery(QueryMetricDataReq req, Integer step, MetricQueryFunction function){
        MetricGroup metricGroup = metricMetaService.getMetricGroupById(req.getMetricGroupId());
        if (Objects.isNull(metricGroup)) {
            throw new BusinessException(ErrorCode.METRIC_GROUP_ERROR.getCode(), "metric group not found");
        }

        if (Objects.isNull(metricGroup.getMetricById(req.getMetricId()))) {
            throw new BusinessException(ErrorCode.METRIC_GROUP_ERROR.getCode(), "metric not found");
        }

        String queryQL = semanticTranslation.translation(
                metricGroup,
                req.getMetricId(),
                req.getLabelFilters(),
                calcIntervalStr(step),
                req.getGroupBy(),
                req.getNamespace()
        );
        log.info("queryMetricData ql:{}", queryQL);
        QueryMetricDataResp response = new QueryMetricDataResp();
        response.setStep(step);
        response.setStartTime(req.getStartTime());
        response.setEndTime(req.getEndTime());
        response.setMetricGroupId(req.getMetricGroupId());
        response.setMetricId(req.getMetricId());
        response.setMetricAlias(metricGroup.getMetricById(req.getMetricId()).getMetricAlias());

        Map<String, List<DataPoint>> promMetricData = function.query(queryQL, req, step);
        if (CollectionUtils.isEmpty(promMetricData)) {
            response.setMetricSeries(Collections.emptyList());
            return response;
        }

        List<MetricSeriesDto> metricSeries =
                promMetricData.keySet().stream().map(key -> datePointToSeries(key, promMetricData.get(key))).collect(Collectors.toList());

        response.setMetricSeries(metricSeries);
        return response;
    }

    @Override
    public BaseResponse<List<String>> getReportedMetric(String targetId, String source) {
        if (!SourceType.SYSTEM.name().equals(source) && !SourceType.CUSTOM.name().equals(source)){
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "source error");
        }

        String targetType = obTargetService.getObTargetType(targetId);
        if (SourceType.CUSTOM.name().equals(source) && Strings.isEmpty(targetId)) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "targetId  is empty");
        }

        return BaseResponse.build(metricStorage.queryMetricName(targetId, targetType, source));
    }

    @Override
    public BaseResponse<Map<String, List<String>>> getReportedLabels(String targetId, String metricNames) {
        if (Strings.isEmpty(metricNames)){
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "metricNames is empty");
        }

        List<String> metricNameList = Arrays.asList(metricNames.split(","));
        if (CollectionUtils.isEmpty(metricNameList)){
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "metricNames is empty");
        }

        String targetType = obTargetService.getObTargetType(targetId);


        Map<String, List<String>> labelMap = new ConcurrentHashMap<>();
        metricNameList.parallelStream().forEach((metricName) -> {
            List<String> labels = metricStorage.queryMetricLabels(targetId, targetType , Collections.singletonList(metricName));
            labelMap.put(metricName, labels);
        });

        return BaseResponse.build(labelMap);
    }

    @Override
    public BaseResponse<Map<String, Set<String>>> queryLabelValues(QueryMetricLabelValuesReq req) {
        if (CollectionUtils.isEmpty(req.getMetricKeys())) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "metricNames is empty");
        }
        if (CollectionUtils.isEmpty(req.getLabels())) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "labels is empty");
        }

        // 对请求的metric和label去重去空
        req.setMetricKeys(req.getMetricKeys().stream().filter(Strings::isNotEmpty).distinct().collect(Collectors.toList()));
        req.setLabels(req.getLabels().stream().filter(Strings::isNotEmpty).collect(Collectors.toList()));

        if (Objects.isNull(req.getStartTime()) || Objects.isNull(req.getEndTime())){
            req.setEndTime(System.currentTimeMillis() / 1000);
            req.setStartTime(req.getEndTime() - 24 * 60 * 60);
        }

        String targetType = obTargetService.getObTargetType(req.getTargetId());
        Map<String, Set<String>> labelValues = metricStorage.queryLabelValues(req, targetType);
        return BaseResponse.build(labelValues);
    }

    @Override
    public MetricAlertPromQLRes genMetricAlertQl(MetricAlertRuleReq req) {
        if (Objects.isNull(req)) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "req is null");
        }
        req.verify();

        MetricGroup metricGroup = metricMetaService.getMetricGroupById(req.getMetricGroupId());
        if (Objects.isNull(metricGroup)) {
            throw new BusinessException(ErrorCode.METRIC_GROUP_ERROR.getCode(), "metric group not found");
        }

       if (!CollectionUtils.isEmpty(req.getTargetIds())){
            metricGroup.setTargetIds(req.getTargetIds());
            metricGroup.setTargetType(obTargetService.getObTargetType(req.getTargetIds().get(0)));
       }

       return semanticTranslation.translationAlertRule(metricGroup, req);
    }

    @Override
    public BaseResponse<QueryMetricDataResp> alertRuleQueryRange(QueryAlertRuleMetricDataReq req) {
        String promQl = genAlertRuleQueryMetricDataQl(req);
        log.info("alert rule query range prom ql :{}", promQl);
        QueryMetricDataResp response = new QueryMetricDataResp();
        response.setStartTime(req.getStartTime());
        response.setEndTime(req.getEndTime());
        response.setStep(req.getStep());
        Map<String, List<DataPoint>> promMetricData = metricStorage.query(promQl, req.getStartTime(), req.getEndTime(), req.getStep());
        if (CollectionUtils.isEmpty(promMetricData)) {
            response.setMetricSeries(Collections.emptyList());
            return BaseResponse.build(response);
        }
        List<MetricSeriesDto> metricSeries =
                promMetricData.keySet().stream().map(key -> datePointToSeries(key, promMetricData.get(key))).collect(Collectors.toList());

        response.setMetricSeries(metricSeries);
        return BaseResponse.build(response);
    }

    /**
     * 根据告警规则指标数据查询场景生成不同查询ql
     * 组合条件为 是否包含主指标触发条件、是否包含其他指标条件
     */
    private String genAlertRuleQueryMetricDataQl(QueryAlertRuleMetricDataReq req){
        MetricAlertPromQLRes metricAlertPromQl = genMetricAlertQl(req.getMetricAlertRule());
        // 条件都为空 默认返回完整查询条件
        if (Objects.isNull(req.getIncludeMainCondition()) && Objects.isNull(req.getIncludeOtherSelect())) {
            return metricAlertPromQl.getWholeAlertQl();
        }

        List<String> promQLList = new ArrayList<>();
        MetricAlertRuleReq metricAlertRule = req.getMetricAlertRule();
        metricAlertRule.getMetricAlertRuleConditions().sort(Comparator.comparingInt(MetricAlertRuleCondition::getMainMetric).reversed());
        for (MetricAlertRuleCondition condition : metricAlertRule.getMetricAlertRuleConditions()) {
            String ql;
            if (condition.getMainMetric() == 1){
                if (req.getIncludeMainCondition()){
                    // 主指标规则包含告警触发条件
                    ql = condition.getAlertExpressQl();
                }else{
                    // 主指标规则不包含告警触发条件
                    ql = condition.getOperatorExpressQl();
                }
            }else {
                if (req.getIncludeOtherSelect()) {
                    // 包含其他指标规则条件
                    ql = condition.getAlertExpressQl();
                }else{
                    break;
                }
            }
            promQLList.add(ql);
        }

        return String.join(" and ", promQLList);
    }

    private MetricSeriesDto datePointToSeries(String seriesName, List<DataPoint> dataPoints){
        MetricSeriesDto metricSeriesDto = new MetricSeriesDto();
        List<Long> timestamp = new ArrayList<>();
        List<Double> values = new ArrayList<>();
        for (DataPoint dataPoint : dataPoints) {
            timestamp.add(dataPoint.getTimestamp());
            values.add(dataPoint.getValue());
        }
        metricSeriesDto.setSeriesName(seriesName);
        metricSeriesDto.setValues(values);
        metricSeriesDto.setTimeStamp(timestamp);
        return metricSeriesDto;
    }

    private String calcIntervalStr(int step){
        return String.format("%ds", step);
    }
}

