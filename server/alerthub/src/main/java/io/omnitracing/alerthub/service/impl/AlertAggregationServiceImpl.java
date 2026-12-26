package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.common.bo.req.AlertAggregationReqBO;
import io.omnitracing.alerthub.common.bo.req.ApmIndexReqBO;
import io.omnitracing.alerthub.common.bo.req.HisIncidentResponderReqBO;
import io.omnitracing.alerthub.common.bo.resp.*;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.enums.AggregationQuerySourceEnum;
import io.omnitracing.alerthub.common.enums.ChartEnum;
import io.omnitracing.alerthub.common.enums.IndicatorDataEnum;
import io.omnitracing.alerthub.common.enums.StatisticsEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.repository.domain.UserGroupMemberPO;
import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.service.*;
import io.omnitracing.alerthub.util.*;
import io.omnitracing.alerthub.web.controller.req.AlertAggregationReqVO;
import io.omnitracing.alerthub.web.controller.resp.AlertUserIndicatorRespVO;
import io.omnitracing.alerthub.web.controller.resp.ServiceAvailabilityRatioRespVO;
import io.omnitracing.alerthub.web.controller.resp.TopFreqAlertRespVO;
import io.omnitracing.alerthub.util.DateUtil;
import io.netty.util.internal.StringUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.http.client.utils.DateUtils;
import org.apache.lucene.search.join.ScoreMode;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.index.query.BoolQueryBuilder;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.search.aggregations.AggregationBuilder;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.Aggregations;
import org.elasticsearch.search.aggregations.bucket.filter.FilterAggregationBuilder;
import org.elasticsearch.search.aggregations.bucket.filter.ParsedFilter;
import org.elasticsearch.search.aggregations.bucket.histogram.*;
import org.elasticsearch.search.aggregations.bucket.nested.ParsedNested;
import org.elasticsearch.search.aggregations.bucket.terms.ParsedStringTerms;
import org.elasticsearch.search.aggregations.bucket.terms.Terms;
import org.elasticsearch.search.aggregations.bucket.terms.TermsAggregationBuilder;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * @create 2024/2/26 15:27
 * @description 告警统计图service
 */
@Service
@Slf4j
public class AlertAggregationServiceImpl implements AlertAggregationService {

    @Autowired
    private RestHighLevelClient restHighLevelClient;
    @Autowired
    private IncidentService incidentService;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private UserGroupMemberService userGroupMemberService;
    @Autowired
    private UserService userService;
    @Autowired
    private IncidentRespondersService incidentRespondersService;
    @Autowired
    private HubAlertSmartDispatchRelationService hubAlertSmartDispatchRelationService;
    @Autowired
    private ApmIndexService apmIndexService;
    @Autowired
    private BusiGroupMemberService busiGroupMemberService;
    @Autowired
    private AlertEventService alertEventService;
    @Autowired
    private HisIncidentEsService hisIncidentEsService;
    @Autowired
    private HisIncidentEventEsService hisIncidentEventEsService;
    @Autowired
    private AlertService alertService;

    private final String DEFAULT_TIME_COST_VAL = "0min";

    @Value("${cnt.log.size.daygap:2}")
    private Integer dayGap;

    @Override
    public AlertChartRespBO queryChartData(AlertAggregationReqBO alertAggregationReqBO) {
        log.info("alertAggregationReqBO is {}",JSON.toJSONString(alertAggregationReqBO));
        ChartEnum chartEnum = ChartEnum.of(alertAggregationReqBO.getChartCode());
        AssertUtils.isNotNull(alertAggregationReqBO.getChartCode(), "统计图code异常");
        if (ChartEnum.SERVICE_ERROR_OVERVIEW.equals(chartEnum)) {
            return buildPieChartData(alertAggregationReqBO);
        } else if (ChartEnum.ALERT_TYPE_OVERVIEW.equals(chartEnum)) {
            return buildPieChartData(alertAggregationReqBO);
        } else if (ChartEnum.DALIY_ERROR_RATE_OVERVIEW.equals(chartEnum)){
            return buildDailyErrorRateBarChartData(alertAggregationReqBO);
        } else {
            return buildDailyAlertCountAndDeNoiseCountChartDate(alertAggregationReqBO);
        }
    }

    @Override
    public List<AlertIndicatorRespBO> queryIndicatorData(AlertAggregationReqBO alertAggregationReqBO) {
        Map<IndicatorDataEnum, List<AlertIndicatorRespBO>> resultMap = new ConcurrentHashMap<>(3);
        //防止线程安全问题，对同一个查询对象的属性进行修改
        AlertAggregationReqBO mttrQueryReqBO = AlertAggregationReqBO.newInstanceFromCopy(alertAggregationReqBO);
        AlertAggregationReqBO mttdQueryReqBO = AlertAggregationReqBO.newInstanceFromCopy(alertAggregationReqBO);
        AlertAggregationReqBO mttaQueryReqBO = AlertAggregationReqBO.newInstanceFromCopy(alertAggregationReqBO);
        CompletableFuture<List<AlertIndicatorRespBO>> mttrCompletableFuture = CompletableFuture.supplyAsync(() -> queryIndicatorData(IndicatorDataEnum.MTTR, mttrQueryReqBO, StatisticsEnum.MTTR_P50, StatisticsEnum.MTTR_P90))
                .whenCompleteAsync((alertIndicatorRespBOS, throwable) -> resultMap.put(IndicatorDataEnum.MTTR, alertIndicatorRespBOS));
        CompletableFuture<List<AlertIndicatorRespBO>> mttaCompletableFuture = CompletableFuture.supplyAsync(() -> queryIndicatorData(IndicatorDataEnum.MTTA, mttdQueryReqBO, StatisticsEnum.MTTA_P50, StatisticsEnum.MTTA_P90))
                .whenCompleteAsync((alertIndicatorRespBOS, throwable) -> resultMap.put(IndicatorDataEnum.MTTA, alertIndicatorRespBOS));
        CompletableFuture<List<AlertIndicatorRespBO>> mttdCompletableFuture = CompletableFuture.supplyAsync(() -> queryIndicatorData(IndicatorDataEnum.MTTD, mttaQueryReqBO, StatisticsEnum.MTTD_P50, StatisticsEnum.MTTD_P90))
                .whenCompleteAsync((alertIndicatorRespBOS, throwable) -> resultMap.put(IndicatorDataEnum.MTTD, alertIndicatorRespBOS));
        //统计底层涉及到较多db查询，使用CompletableFuture异步执行，最后聚合
        CompletableFuture[] completableFutureArr = new CompletableFuture[]{mttrCompletableFuture, mttaCompletableFuture, mttdCompletableFuture};
        CompletableFuture<Void> totalCountCompletableFuture = CompletableFuture.allOf(completableFutureArr);
        totalCountCompletableFuture.join();
        List<AlertIndicatorRespBO> resultList = new ArrayList<>();
        resultList.addAll(resultMap.get(IndicatorDataEnum.MTTR));
        resultList.addAll(resultMap.get(IndicatorDataEnum.MTTA));
        resultList.addAll(resultMap.get(IndicatorDataEnum.MTTD));
        if(AggregationQuerySourceEnum.ALERT_HUB.getCode().equals(alertAggregationReqBO.getSource())) {
            resultList.add(this.queryDeNoiseRate(alertAggregationReqBO));
        }
        return resultList;
    }

    /**
     * 查询指标数据
     *
     * @param indicatorDataEnum
     * @param newQueryReqBO
     * @param avgEnum
     * @param maxEnum
     * @return
     */
    private List<AlertIndicatorRespBO> queryIndicatorData(IndicatorDataEnum indicatorDataEnum, AlertAggregationReqBO newQueryReqBO, StatisticsEnum avgEnum, StatisticsEnum maxEnum) {
        boolean isAllGroupMatch = newQueryReqBO.isAllGroupQuery();
        //如果是全组别查询 或者 指定业务组查询
        List<AlertIndicatorRespBO> resultList = new ArrayList<>();
        if (!isAllGroupMatch && CollectionUtils.isEmpty(newQueryReqBO.getBizGroupIdList())) {
            return Collections.emptyList();
        }
        HisIncidentDataRespBO respBO = null;
        if (IndicatorDataEnum.MTTA.equals(indicatorDataEnum)) {
            respBO = incidentService.queryAvgAndMaxAckTimeCost(newQueryReqBO);
        } else if (IndicatorDataEnum.MTTR.equals(indicatorDataEnum)) {
            respBO = incidentService.queryAvgAndMaxCloseTimeCost(newQueryReqBO);
        } else if (IndicatorDataEnum.MTTD.equals(indicatorDataEnum)) {
            respBO = alertService.queryAvgAndMaxDiscoverTimeCost(newQueryReqBO);
        }
        resultList.add(new AlertIndicatorRespBO(avgEnum.getId(),avgEnum.getName(), covertAvgValue(respBO)));
        resultList.add(new AlertIndicatorRespBO(maxEnum.getId(),maxEnum.getName(), covertMaxValue(respBO)));
        return resultList;
    }

    @Override
    public BasePageData<AlertUserIndicatorRespVO> queryUserIndicator(AlertAggregationReqBO alertAggregationReqBO) {
        List<AlertUserIndicatorRespVO> dataList = new ArrayList<>();
        boolean isAllGroupQuery = alertAggregationReqBO.isAllGroupQuery();
        List<UserPO> userPOList;
        if (isAllGroupQuery) {
            userPOList = userService.queryAllUser();
        } else {
            List<UserGroupMemberPO> userGroupMemberPOS = userGroupMemberService.queryInGroupId(alertAggregationReqBO.getUserGroupIdList());
            List<Long> userIdList = userGroupMemberPOS.stream().map(userGroupMemberPO -> userGroupMemberPO.getUserId()).collect(Collectors.toList());
            userPOList = userService.queryByUserIds(userIdList);
        }
        if (CollectionUtils.isEmpty(userPOList)) {
            return BasePageData.emptyPage();
        }
        List<String> usernameList = userPOList.stream().map(userPO -> userPO.getUsername()).collect(Collectors.toList());
        HisIncidentResponderReqBO hisIncidentResponderReqBO = new HisIncidentResponderReqBO();
        hisIncidentResponderReqBO.setResponderList(usernameList);
        hisIncidentResponderReqBO.setStartTime(alertAggregationReqBO.getStartTime());
        hisIncidentResponderReqBO.setEndTime(alertAggregationReqBO.getEndTime());
        //用户纬度的总告警数，未处理告警数，告警关闭时间，告警认领时间
        HisIncidentRespondersFutureResultMap hisIncidentRespondersFutureResultMap = new HisIncidentRespondersFutureResultMap();
        List<CompletableFuture> completableFutureList = new ArrayList<>();
        completableFutureList.add(CompletableFuture.supplyAsync(() -> incidentRespondersService.countIncident(hisIncidentResponderReqBO)).whenCompleteAsync((totalIncidentCountList, throwable) -> hisIncidentRespondersFutureResultMap.setTotalIncidentCountList(totalIncidentCountList)));
        completableFutureList.add(CompletableFuture.supplyAsync(() -> incidentRespondersService.countUserNotAckIncident(hisIncidentResponderReqBO)).whenCompleteAsync((totalUserNotAckIncidentList, throwable) -> hisIncidentRespondersFutureResultMap.setTotalNotAckIncidentCountList(totalUserNotAckIncidentList)));
        completableFutureList.add(CompletableFuture.supplyAsync(() -> incidentRespondersService.countMaxAndAvgCloseTimeCost(hisIncidentResponderReqBO)).whenCompleteAsync((maxAndAvgCloseTimeCostList, throwable) -> hisIncidentRespondersFutureResultMap.setCloseTimeResultList(maxAndAvgCloseTimeCostList)));
        completableFutureList.add(CompletableFuture.supplyAsync(() -> incidentRespondersService.countMaxAndAvgAckTimeCost(hisIncidentResponderReqBO)).whenCompleteAsync((maxAndAvgAckTimeCostList, throwable) -> hisIncidentRespondersFutureResultMap.setAcktTimeResultList(maxAndAvgAckTimeCostList)));
        CompletableFuture queryEnd = CompletableFuture.allOf(completableFutureList.toArray(new CompletableFuture[completableFutureList.size()]));
        queryEnd.join();

        Map<String,HisIncidentRespondersDataRespBO> ackTimeCostMap = hisIncidentRespondersFutureResultMap.getAcktTimeResultList().stream().collect(Collectors.toMap(HisIncidentRespondersDataRespBO::getUsername,item->item));
        Map<String,HisIncidentRespondersDataRespBO> closeTimeCostMap = hisIncidentRespondersFutureResultMap.getCloseTimeResultList().stream().collect(Collectors.toMap(HisIncidentRespondersDataRespBO::getUsername,item->item));
        Map<String, Integer> totalCountMap = hisIncidentRespondersFutureResultMap.getTotalIncidentCountList().stream().collect(Collectors.toMap(HisIncidentRespondersCountRespBO::getUsername, HisIncidentRespondersCountRespBO::getCount));
        Map<String, Integer> totalNotAckCountMap = hisIncidentRespondersFutureResultMap.getTotalNotAckIncidentCountList().stream().collect(Collectors.toMap(HisIncidentRespondersCountRespBO::getUsername, HisIncidentRespondersCountRespBO::getCount));

        Map<String, AlertUserIndicatorRespVO> dataResultMap = new ConcurrentHashMap<>();
        for (UserPO userPO : userPOList) {
            HisIncidentResponderReqBO newQueryReqBO = new HisIncidentResponderReqBO();
            BeanUtils.copyProperties(hisIncidentResponderReqBO, newQueryReqBO);
            newQueryReqBO.setResponder(userPO.getUsername());
            AlertUserIndicatorRespVO alertUserIndicatorRespVO = countUserIndicatorResp(newQueryReqBO, totalCountMap,totalNotAckCountMap,ackTimeCostMap,closeTimeCostMap);
            dataResultMap.put(alertUserIndicatorRespVO.getUsername(), alertUserIndicatorRespVO);
        }
        for (String username : dataResultMap.keySet()) {
            AlertUserIndicatorRespVO result = dataResultMap.get(username);
            dataList.add(result);
        }
        return PageListUtils.pageQuery(dataList, alertAggregationReqBO.getPageNo(), alertAggregationReqBO.getPageSize());
    }

    @Override
    public BasePageData<ServiceAvailabilityRatioRespVO> queryAvailabilityRatio(AlertAggregationReqBO alertAggregationReqBO) {
        return BasePageData.emptyPage();
    }

    @Override
    public List<TopFreqAlertRespVO> queryTopFreqAlert(AlertAggregationReqVO alertAggregationReqVO) {
        return hisIncidentEsService.queryTopFreqAlert(alertAggregationReqVO);
    }

    /**
     * 查询降噪比
     *
     * @param alertAggregationReqBO
     * @return
     */
    private AlertIndicatorRespBO queryDeNoiseRate(AlertAggregationReqBO alertAggregationReqBO) {
        // 降噪比统一只看一定时间内的数据
        AlertAggregationReqBO newQuery = new AlertAggregationReqBO();
        BeanUtils.copyProperties(alertAggregationReqBO, newQuery);
        newQuery.setStartTime((long) DateUtil.getSecondTimestampTwo(DateUtil.addDay(new Date(), -dayGap)));
        newQuery.setEndTime((long) DateUtil.getSecondTimestampTwo(new Date()));
        try {
            log.info("startDeNoiseQuery");
            //故障总数
            Long incidentCount = hisIncidentEsService.countIncidentRecords(newQuery);
            Long eventCount = hisIncidentEventEsService.countIncidentEventRecords(newQuery);
            eventCount = eventCount + alertEventService.countOriginErrorLog(newQuery);
            log.info("incidentCount is {},eventCount is {},newQuery is {}",incidentCount,eventCount,JSON.toJSONString(newQuery));
            if (eventCount != 0) {
                //故障数 - 总故障数, 后续再取倒数
                double rate = (double)incidentCount / eventCount;
                return new AlertIndicatorRespBO(StatisticsEnum.DENOISY_RATE.getId(),StatisticsEnum.DENOISY_RATE.getName(), revertRateFormat(String.valueOf(rate)));
            }
        } catch (Exception e) {
            log.error("queryDeNoiseRate error:", e);
        }
        return new AlertIndicatorRespBO(StatisticsEnum.DENOISY_RATE.getId(),StatisticsEnum.DENOISY_RATE.getName(), AlertDispatcherConstants.DEFAULT_NULL_DESC);
    }




    /**
     * 计算每个用户的mttr，mtta指标，告警总数
     *
     * @param hisIncidentResponderReqBO
     * @param totalCountMap
     * @param totalNotAckCountMap
     * @param ackTimeCostMap
     * @param closeTimeCostMap
     * @return
     */
    private AlertUserIndicatorRespVO countUserIndicatorResp(HisIncidentResponderReqBO hisIncidentResponderReqBO,
                                                            Map<String, Integer> totalCountMap,
                                                            Map<String,Integer> totalNotAckCountMap,
                                                            Map<String,HisIncidentRespondersDataRespBO> ackTimeCostMap,
                                                            Map<String,HisIncidentRespondersDataRespBO> closeTimeCostMap
    ) {
        String username = hisIncidentResponderReqBO.getResponder();
        hisIncidentResponderReqBO.setResponder(username);
        AlertUserIndicatorRespVO alertUserIndicatorRespVO = new AlertUserIndicatorRespVO();
        alertUserIndicatorRespVO.setUsername(username);
        HisIncidentRespondersDataRespBO closeTimeCostDataResp = closeTimeCostMap.get(username);
        if (closeTimeCostDataResp == null) {
            alertUserIndicatorRespVO.setMttrAvg("-");
            alertUserIndicatorRespVO.setMttrP50("-");
            alertUserIndicatorRespVO.setMttrMax("-");
            alertUserIndicatorRespVO.setMttrP90("-");
        } else {
            String avgVal = TimeUtils.secondsToTime(closeTimeCostDataResp.getAvgVal());
            String maxVal = TimeUtils.secondsToTime(closeTimeCostDataResp.getMaxVal());
            alertUserIndicatorRespVO.setMttrAvg(avgVal);
            alertUserIndicatorRespVO.setMttrP50(avgVal);
            alertUserIndicatorRespVO.setMttrMax(maxVal);
            alertUserIndicatorRespVO.setMttrP90(maxVal);
        }
        HisIncidentRespondersDataRespBO ackTimeCostDataResp = ackTimeCostMap.get(username);

        if (ackTimeCostDataResp == null) {
            alertUserIndicatorRespVO.setMttaAvg("-");
            alertUserIndicatorRespVO.setMttaP50("-");
            alertUserIndicatorRespVO.setMttaMax("-");
            alertUserIndicatorRespVO.setMttaP90("-");
        } else {
            String avgVal = TimeUtils.secondsToTime(ackTimeCostDataResp.getAvgVal());
            String maxVal = TimeUtils.secondsToTime(ackTimeCostDataResp.getMaxVal());
            alertUserIndicatorRespVO.setMttaAvg(avgVal);
            alertUserIndicatorRespVO.setMttaP50(avgVal);
            alertUserIndicatorRespVO.setMttaMax(maxVal);
            alertUserIndicatorRespVO.setMttaP90(maxVal);
        }
        alertUserIndicatorRespVO.setAlertCount(totalCountMap.getOrDefault(username, 0));
        alertUserIndicatorRespVO.setAlertNotAckCount(totalNotAckCountMap.getOrDefault(username,0));
        return alertUserIndicatorRespVO;
    }


    /**
     * 查询服务的可用性
     *
     * @param apmIndexReqBO
     * @return
     */
    private String countServiceAvailabilityRatio(ApmIndexReqBO apmIndexReqBO) {
        SearchSourceBuilder searchSourceBuilder = new SearchSourceBuilder();
        //目前只统计指标类异常
        List<String> termsList = JSON.parseArray(apolloApplicationConfig.getAggregationServiceName(), String.class);
        BoolQueryBuilder timeGapQueryBuilder = QueryBuilders.boolQuery()
                .should(QueryBuilders.boolQuery().must(QueryBuilders.rangeQuery("closeTime").gt(0)).must(QueryBuilders.rangeQuery("startTime").gte(apmIndexReqBO.getStartTime()).lte(apmIndexReqBO.getEndTime())))
                .should(QueryBuilders.boolQuery().must(QueryBuilders.rangeQuery("closeTime").gt(0)).must(QueryBuilders.rangeQuery("closeTime").gte(apmIndexReqBO.getStartTime()).lte(apmIndexReqBO.getEndTime())))
                .should(QueryBuilders.boolQuery().must(QueryBuilders.rangeQuery("startTime").gte(apmIndexReqBO.getStartTime()).lte(apmIndexReqBO.getEndTime())).must(QueryBuilders.termQuery("closeTime", 0)))
                .should(QueryBuilders.boolQuery().must(QueryBuilders.rangeQuery("startTime").lte(apmIndexReqBO.getStartTime())).must(QueryBuilders.termQuery("closeTime", 0)));
        BoolQueryBuilder multiQueryBuilder = QueryBuilders.boolQuery().must(timeGapQueryBuilder)
                .must(QueryBuilders.nestedQuery("labels", QueryBuilders.boolQuery().must(QueryBuilders.termsQuery("labels.key", termsList)).must(QueryBuilders.matchQuery("labels.val", apmIndexReqBO.getServiceName())), ScoreMode.None));
        searchSourceBuilder.query(multiQueryBuilder);
        //最多1000个故障统计
        searchSourceBuilder.size(apolloApplicationConfig.getMaxIncidentAggregationQueryCount());
        String[] includeFieldArr = {"startTime", "closeTime"};
        searchSourceBuilder.fetchSource(includeFieldArr, new String[]{});
        SearchRequest searchRequest = new SearchRequest();
        searchRequest.indices(apolloApplicationConfig.getAlertHubIncidentIndexName());
        searchRequest.source(searchSourceBuilder);
        try {
            SearchResponse response = restHighLevelClient.search(searchRequest, RequestOptions.DEFAULT);
            List<ErrorTimeGapRespBO> esQueryResultList = EsResponseUtil.resultList(response, ErrorTimeGapRespBO.class);
            long queryBegin = apmIndexReqBO.getStartTime();
            long queryEnd = apmIndexReqBO.getEndTime();
            List<ErrorTimeGapRespBO> handleList = new ArrayList<>();
            for (ErrorTimeGapRespBO errorTimeGapRespBO : esQueryResultList) {
                ErrorTimeGapRespBO newItem = new ErrorTimeGapRespBO();
                if (errorTimeGapRespBO.getStartTime() < queryBegin) {
                    newItem.setStartTime(0);
                } else {
                    newItem.setStartTime(errorTimeGapRespBO.getStartTime() - queryBegin);
                }
                if (errorTimeGapRespBO.getCloseTime() == 0) {
                    newItem.setCloseTime(queryEnd - queryBegin);
                } else if (errorTimeGapRespBO.getCloseTime() > queryEnd) {
                    newItem.setCloseTime(queryEnd - queryBegin);
                } else {
                    newItem.setCloseTime(errorTimeGapRespBO.getCloseTime() - queryBegin);
                }
                handleList.add(newItem);
            }
            List<ErrorTimeGapRespBO> sortList = handleList.stream().sorted(Comparator.comparing(ErrorTimeGapRespBO::getStartTime)).collect(Collectors.toList());
            MergeErrorTimeGapUtil mergeErrorTimeGapUtil = new MergeErrorTimeGapUtil();
            for (int i = 0; i < sortList.size(); i++) {
                mergeErrorTimeGapUtil.push(sortList.get(i));
            }
            long totalErrorTimeCount = mergeErrorTimeGapUtil.count();
            long totalQueryGap = queryEnd - queryBegin;
            double errorRate = (double) totalErrorTimeCount / (double) totalQueryGap;
            return revertRateFormat(String.valueOf(errorRate));
        } catch (Exception e) {
            log.error("es query error :", e);
        }
        return null;
    }


    /**
     * 标准化成功率数值
     *
     * @param resultRate
     * @return
     */
    private static String formatServiceSuccessRate(String resultRate) {
        if (StringUtil.isNullOrEmpty(resultRate)) {
            return "100%";
        }
        double rate = Double.parseDouble(resultRate);
        double avaiableRate = ((double) 1 - rate) * 100;
        BigDecimal b = new BigDecimal(avaiableRate);
        double d = b.setScale(3, BigDecimal.ROUND_DOWN).doubleValue();
        return d + "%";
    }


    /**
     * 标准化成功率数值
     *
     * @param resultRate
     * @return
     */
    private static String revertRateFormat(String resultRate) {
        if (StringUtil.isNullOrEmpty(resultRate)) {
            return AlertDispatcherConstants.DEFAULT_NULL_DESC;
        }
        double rate = Double.parseDouble(resultRate);
        double avaiableRate = ((double) 1 - rate) * 100;
        BigDecimal b = new BigDecimal(avaiableRate);
        double d = b.setScale(3, BigDecimal.ROUND_DOWN).doubleValue();
        return d + "%";
    }

    /**
     * 每日异常告警数柱状图统计数据查询
     *
     * @param alertAggregationReqBO
     * @return
     */
    private AlertChartRespBO buildDailyErrorRateBarChartData(AlertAggregationReqBO alertAggregationReqBO) {
        boolean isAllGroupMatch = alertAggregationReqBO.isAllGroupQuery();
        if (!isAllGroupMatch && CollectionUtils.isEmpty(alertAggregationReqBO.getBizGroupIdList())) {
            return AlertChartRespBO.emptyData(alertAggregationReqBO.getChartCode());
        }
        AlertChartRespBO alertChartRespBO = new AlertChartRespBO();
        alertChartRespBO.setChartType(ChartEnum.DALIY_ERROR_RATE_OVERVIEW.getCode());
        List<? extends Histogram.Bucket> buckets = hisIncidentEsService.queryDailyAlertCountFromEs(alertAggregationReqBO);
        List<AbstractChartDataRespBO> barChartRespBOList = new ArrayList<>();
        for (Histogram.Bucket bucket : buckets) {
            AlertCountChartRespBO alertCountChartRespBO = new AlertCountChartRespBO();
            Long currentTimestamp = Long.valueOf(new BigDecimal(bucket.getKeyAsString()).toPlainString());
            DateTimeFormatter ftf = DateTimeFormatter.ofPattern("yyyy-MM-dd");
            String timeStr = ftf.format(LocalDateTime.ofInstant(Instant.ofEpochSecond(currentTimestamp), ZoneId.systemDefault()));
            alertCountChartRespBO.setXData(timeStr);
            alertCountChartRespBO.setYData(String.valueOf(bucket.getDocCount()));
            barChartRespBOList.add(alertCountChartRespBO);
        }
        alertChartRespBO.setDataList(barChartRespBOList);
        return alertChartRespBO;
    }


    /**
     * 每日异常告警数，降噪数柱状统计图
     *
     * @param alertAggregationReqBO
     * @return
     */
    private AlertChartRespBO buildDailyAlertCountAndDeNoiseCountChartDate(AlertAggregationReqBO alertAggregationReqBO) {
        //查询每天的告警次数
        List<? extends Histogram.Bucket> incidentBucket = hisIncidentEsService.queryDailyAlertCountFromEs(alertAggregationReqBO);
        List<? extends Histogram.Bucket> alertEventBucket = hisIncidentEventEsService.queryDailyEventCountFromEs(alertAggregationReqBO);
        List<AbstractChartDataRespBO> alertCountDeNoiseChartRespBOS = new ArrayList<>();
        Map<String,AlertCountDeNoiseChartRespBO> alertCountDeNoiseChartRespBOMap = new HashMap<>();
        for (Histogram.Bucket bucket : incidentBucket) {
            Long currentTimestamp = Long.valueOf(new BigDecimal(bucket.getKeyAsString()).toPlainString());
            DateTimeFormatter ft = DateTimeFormatter.ofPattern("yyyy-MM-dd");
            String timeStr = ft.format(LocalDateTime.ofInstant(Instant.ofEpochSecond(currentTimestamp), ZoneId.systemDefault()));
            AlertCountDeNoiseChartRespBO alertCountDeNoiseChartRespBO = new AlertCountDeNoiseChartRespBO();
            alertCountDeNoiseChartRespBO.setAlertCount((int) bucket.getDocCount());
            alertCountDeNoiseChartRespBO.setTime(timeStr);
            alertCountDeNoiseChartRespBOMap.put(timeStr,alertCountDeNoiseChartRespBO);
        }
        for (Histogram.Bucket bucket : alertEventBucket) {
            Date bucketTime = DateUtils.parseDate(bucket.getKeyAsString(),new String[]{"yyyy-MM-dd HH:mm:ss"});
            SimpleDateFormat ft = new SimpleDateFormat ("yyyy-MM-dd");
            String timeStr = ft.format(bucketTime);
            AlertCountDeNoiseChartRespBO alertCountDeNoiseChartRespBO = alertCountDeNoiseChartRespBOMap.get(timeStr);
            if (alertCountDeNoiseChartRespBO == null) {
                alertCountDeNoiseChartRespBO = new AlertCountDeNoiseChartRespBO();
                alertCountDeNoiseChartRespBO.setTime(timeStr);
            }
            alertCountDeNoiseChartRespBO.setEventCount((int) bucket.getDocCount());
            alertCountDeNoiseChartRespBOMap.put(timeStr,alertCountDeNoiseChartRespBO);
        }
        List<String> timeKeyList = alertCountDeNoiseChartRespBOMap.keySet().stream()
                .sorted(Comparator.comparing(key -> key))
                .collect(Collectors.toList());
        for (String timeKey : timeKeyList) {
            alertCountDeNoiseChartRespBOS.add(alertCountDeNoiseChartRespBOMap.get(timeKey));
        }
        AlertChartRespBO alertChartRespBO = new AlertChartRespBO();
        alertChartRespBO.setChartType(ChartEnum.DALIY_ERROR_RATE_DE_NOISE_RATE_OVERVIEW.getCode());
        alertChartRespBO.setDataList(alertCountDeNoiseChartRespBOS);
        return alertChartRespBO;
    }

    /**
     * 饼状图统计数据查询
     *
     * @param alertAggregationReqBO
     * @return
     */
    private AlertChartRespBO buildPieChartData(AlertAggregationReqBO alertAggregationReqBO) {
        boolean isAllGroupMatch = alertAggregationReqBO.isAllGroupQuery();
        if (!isAllGroupMatch && CollectionUtils.isEmpty(alertAggregationReqBO.getBizGroupIdList())) {
            return AlertChartRespBO.emptyData(alertAggregationReqBO.getChartCode());
        }
        AlertChartRespBO alertChartRespBO = new AlertChartRespBO();
        alertChartRespBO.setChartType(alertAggregationReqBO.getChartCode());
        List<String> termsValues = new ArrayList<>();
        if (ChartEnum.SERVICE_ERROR_OVERVIEW.getCode().equals(alertAggregationReqBO.getChartCode())) {
            termsValues = JSON.parseArray(apolloApplicationConfig.getServiceErrorTermsValues(),String.class);
        } else if (ChartEnum.ALERT_TYPE_OVERVIEW.getCode().equals(alertAggregationReqBO.getChartCode())) {
            termsValues = JSON.parseArray(apolloApplicationConfig.getAlertTypeTermsValues(),String.class);
        }
        SearchSourceBuilder searchSourceBuilder = new SearchSourceBuilder();
        searchSourceBuilder.size(0);
        BoolQueryBuilder multiBoolQueryBuilder = QueryBuilders.boolQuery();
        multiBoolQueryBuilder.must(QueryBuilders.rangeQuery("startTime").gte(alertAggregationReqBO.getStartTime()).lte(alertAggregationReqBO.getEndTime()));
        //具体业务组的查询
        if (!isAllGroupMatch) {
            multiBoolQueryBuilder.must(QueryBuilders.termsQuery("groupId", alertAggregationReqBO.getBizGroupIdList()));
        }
        searchSourceBuilder.query(multiBoolQueryBuilder);
        SearchRequest searchRequest = new SearchRequest();
        searchRequest.indices(apolloApplicationConfig.getAlertHubIncidentIndexName());

        AggregationBuilder serviceNameAgg = AggregationBuilders.nested("labels_nested", "labels");
        BoolQueryBuilder boolQueryBuilder = new BoolQueryBuilder();
        boolQueryBuilder.filter(QueryBuilders.termsQuery("labels.key", termsValues));

        TermsAggregationBuilder termsAggregationBuilder = AggregationBuilders
                .terms("labels_key_aggs")
                .field("labels.val")
                //最多200种label
                .size(200);

        FilterAggregationBuilder filterAggregationBuilder = AggregationBuilders
                .filter("filter_labels_val", boolQueryBuilder).subAggregation(termsAggregationBuilder);

        serviceNameAgg.subAggregation(filterAggregationBuilder);
        searchSourceBuilder.aggregation(serviceNameAgg);
        searchRequest.source(searchSourceBuilder);
        try {
            SearchResponse response = restHighLevelClient.search(searchRequest, RequestOptions.DEFAULT);
            Aggregations aggregations = response.getAggregations();
            ParsedNested parsedNested = aggregations.get("labels_nested");
            Aggregations nestedAggregations = parsedNested.getAggregations();
            ParsedFilter parsedFilter = nestedAggregations.get("filter_labels_val");
            ParsedStringTerms parsedStringTerms = parsedFilter.getAggregations().get("labels_key_aggs");
            List<? extends Terms.Bucket> buckets = parsedStringTerms.getBuckets();
            List<AbstractChartDataRespBO> pieChartRespBOList = new ArrayList<>();
            for (Terms.Bucket bucket : buckets) {
                //前端交互key和value一致需要
                PieChartRespBO pieChartRespBO = new PieChartRespBO();
                pieChartRespBO.setName(bucket.getKeyAsString());
                pieChartRespBO.setValue(String.valueOf(bucket.getDocCount()));
                pieChartRespBOList.add(pieChartRespBO);
            }
            alertChartRespBO.setDataList(pieChartRespBOList);
            return alertChartRespBO;
        } catch (Exception e) {
            log.error("query es error:", e);
        }
        return AlertChartRespBO.emptyData(alertAggregationReqBO.getChartCode());
    }

    private String covertAvgValue(HisIncidentDataRespBO respBO) {
        return respBO != null ? TimeUtils.secondsToTime(respBO.getAvgVal()) : DEFAULT_TIME_COST_VAL;
    }

    private String covertMaxValue(HisIncidentDataRespBO respBO) {
        return respBO != null ? TimeUtils.secondsToTime(respBO.getMaxVal()) : DEFAULT_TIME_COST_VAL;
    }
}
