package io.omnitracing.alerthub.service;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.async.event.IncidentRecoverEvent;
import io.omnitracing.alerthub.async.event.IncidentTriggeredEvent;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.common.bo.req.AlertAggregationReqBO;
import io.omnitracing.alerthub.common.bo.resp.HisIncidentDataRespBO;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.constants.AlertEventConstants;
import io.omnitracing.alerthub.common.enums.IncidentProgressEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.dto.operate.AuditAck;
import io.omnitracing.alerthub.dto.operate.AuditRslv;
import io.omnitracing.alerthub.dto.operate.AuditSnooze;
import io.omnitracing.alerthub.dto.operate.AuditWake;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.exception.ErrorCode;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.repository.domain.HisAlertPO;
import io.omnitracing.alerthub.repository.domain.HisIncidentPO;
import io.omnitracing.alerthub.repository.domain.HisIncidentRespondersPO;
import io.omnitracing.alerthub.repository.mapper.HisIncidentMapper;
import io.omnitracing.alerthub.service.impl.AlertService;
import io.omnitracing.alerthub.service.impl.IncidentRespondersService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.req.GenMockIncidentReq;
import io.omnitracing.alerthub.web.controller.req.IncidentAlertReq;
import io.omnitracing.alerthub.web.controller.req.IncidentPageSearchRequest;
import io.omnitracing.alerthub.web.controller.req.N9eAlertRsp;
import io.omnitracing.alerthub.web.controller.resp.AlertInfoVO;
import io.omnitracing.alerthub.web.controller.resp.IncidentAlertVO;
import io.omnitracing.alerthub.web.controller.resp.IncidentInfoVO;
import io.omnitracing.alerthub.util.DateUtil;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.util.Strings;
import org.apache.lucene.search.join.ScoreMode;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.index.query.BoolQueryBuilder;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.search.SearchHit;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.elasticsearch.search.sort.SortOrder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

import static java.util.stream.Collectors.groupingBy;

@Service
public class IncidentService extends ServiceImpl<HisIncidentMapper, HisIncidentPO> {

    private static final Logger log = LoggerFactory.getLogger(IncidentService.class);

//    private static final int MAX_SNOOZED_MINUTES = 120;
    private static final int MAX_SNOOZED_MINUTES = 60 * 24 * 7;

    @Autowired
    private HisIncidentMapper incidentMapper;

    @Autowired
    private IncidentRespondersService incidentRespondersService;

    @Autowired
    private AlertService alertService;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private EventBus eventBus;

    @Autowired
    private AlertEventService alertEventService;

    @Autowired
    private RestHighLevelClient restHighLevelClient;

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    /** Replaces the Dubbo AnalysisSummaryFacade reference (ADR-0002). */
    @Autowired
    private io.omnitracing.alerthub.client.ai.ObservationAiClient observationAiClient;

    @Autowired
    private AlertHubAsyncEsSyncService alertHubAsyncEsSyncService;

    public IncidentService() {
    }

    public boolean updateIncident(HisIncidentPO entity) {
        boolean updated = incidentMapper.updateById(entity) > 0;
        if (updated) {
            alertHubAsyncEsSyncService.syncIncidentByIdAsync(entity.getId());
        }
        return updated;
    }

    public HisIncidentPO getByIncidentId(String iid) {
        return incidentMapper.selectOne(new LambdaQueryWrapper<HisIncidentPO>()
                .eq(HisIncidentPO::getIncidentId, iid));
    }

    public IncidentInfoVO getIncidentInfo(String iid) throws BizException {
        HisIncidentPO entity = this.getByIncidentId(iid);
        if (entity == null) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "incident not found by id " + iid);
        }

        IncidentInfoVO result = convertToIncidentVO(entity);

        List<HisIncidentRespondersPO> responders = incidentRespondersService.list(new LambdaQueryWrapper<HisIncidentRespondersPO>()
                .eq(HisIncidentRespondersPO::getIncidentId, iid)
                .orderByAsc(HisIncidentRespondersPO::getAssignedAt));
        if (!responders.isEmpty()) {
            responders.forEach(po -> result.addResponder(new IncidentInfoVO.Responder(po.getResponderId(), po.getAssignedAt(), po.getAckAt())));
        }

        return result;
    }

    /**
     * 添加故障分派记录
     *
     * @param usernameList
     * @param incidentId
     */
    public void addIncidentResponder(List<String> usernameList, String incidentId) {
        AssertUtils.isNotEmpty(usernameList, "分配人员名称不能为空");
        LambdaQueryWrapper<HisIncidentRespondersPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(HisIncidentRespondersPO::getIncidentId, incidentId);
        List<HisIncidentRespondersPO> currentRecord = incidentRespondersService.getBaseMapper().selectList(queryWrapper);
        List<String> currentUsernameList = currentRecord.stream().map(HisIncidentRespondersPO::getResponderId).collect(Collectors.toList());
        //取差集，写入
        List<String> diffUsernameList = usernameList.stream().filter(item -> !currentUsernameList.contains(item)).distinct().collect(Collectors.toList());
        List<HisIncidentRespondersPO> hisIncidentRespondersPOS = new ArrayList<>();
        long currentTime = System.currentTimeMillis() / 1000;
        for (String username : diffUsernameList) {
            HisIncidentRespondersPO hisIncidentRespondersPO = new HisIncidentRespondersPO();
            hisIncidentRespondersPO.setResponderId(username);
            hisIncidentRespondersPO.setAssignedAt(currentTime);
            hisIncidentRespondersPO.setIncidentId(incidentId);
            hisIncidentRespondersPOS.add(hisIncidentRespondersPO);
        }
        incidentRespondersService.saveBatch(hisIncidentRespondersPOS);
        if (!hisIncidentRespondersPOS.isEmpty()) {
            alertHubAsyncEsSyncService.syncIncidentByIncidentIdAsync(incidentId);
        }
    }

    public BasePageData<IncidentInfoVO> searchIncidents(IncidentPageSearchRequest pageRequest) {
        if (pageRequest == null) {
            pageRequest = new IncidentPageSearchRequest();
        }

        final int pageNo = Optional.ofNullable(pageRequest.getPageNo()).orElse(1);
        final int pageSize = Optional.ofNullable(pageRequest.getPageSize()).orElse(10);

        SearchSourceBuilder builder = new SearchSourceBuilder();
        builder.size(pageSize);
        builder.from((pageNo - 1) * pageSize);
        builder.trackTotalHits(true);
        builder.sort("lastTime", SortOrder.DESC);

        BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();
        if (pageRequest.getProgress() != null) {
            BoolQueryBuilder nestedBoolQuery = QueryBuilders.boolQuery();
            pageRequest.getProgress().stream()
                    .filter(Objects::nonNull)
                    .forEach(progress -> {
                        if ("wait".equalsIgnoreCase(progress)) {
                            nestedBoolQuery.should(QueryBuilders.termQuery("progress", "triggered"));
                            nestedBoolQuery.should(QueryBuilders.termQuery("progress", "processing"));
                        } else {
                            nestedBoolQuery.should(QueryBuilders.termQuery("progress", progress));
                        }
                    });
            boolQuery.must(nestedBoolQuery);
        }
        if (pageRequest.getStartTime() != null && pageRequest.getEndTime() != null) {
            boolQuery.must(QueryBuilders.rangeQuery("startTime")
                    .gte(pageRequest.getStartTime())
                    .lte(pageRequest.getEndTime()));
        }
        if (pageRequest.getSeverity() != null) {
            BoolQueryBuilder nestedBoolQuery = QueryBuilders.boolQuery();
            pageRequest.getSeverity().stream()
                    .map(StatusEnum::getByCode)
                    .filter(Objects::nonNull)
                    .map(StatusEnum::getVal)
                    .forEach(severity -> nestedBoolQuery.should(QueryBuilders.termQuery("severity", severity)));
            boolQuery.must(nestedBoolQuery);
        }
        if (StringUtils.isNotBlank(pageRequest.getTitle())) {
            boolQuery.must(QueryBuilders.matchPhrasePrefixQuery("title", pageRequest.getTitle()));
        }
        if (StringUtils.isNotBlank(pageRequest.getIncidentId())) {
            boolQuery.must(QueryBuilders.termQuery("incidentId", pageRequest.getIncidentId()));
        }
        if (pageRequest.getGroupIds() != null) {
            BoolQueryBuilder nestedBoolQuery = QueryBuilders.boolQuery();
            pageRequest.getGroupIds().stream()
                    .filter(Objects::nonNull)
                    .forEach(gid -> nestedBoolQuery.should(QueryBuilders.termQuery("groupId", gid)));
            boolQuery.must(nestedBoolQuery);
        }
        if (pageRequest.getLabels() != null) {
            pageRequest.getLabels().forEach((k, v) -> {
                if (StringUtils.isBlank(k) || StringUtils.isBlank(v)) {
                    return;
                }
                if (k.startsWith("labels.")) {
                    k = k.substring(7);
                }
                boolQuery.must(QueryBuilders.nestedQuery(
                        "labels",
                        QueryBuilders.boolQuery()
                                .must(QueryBuilders.termQuery("labels.key", k))
                                .must(QueryBuilders.termQuery("labels.val", v)),
                        ScoreMode.None
                ));
            });
        }
        if (pageRequest.getResponderIds() != null) {
            BoolQueryBuilder nestedBoolQuery = QueryBuilders.boolQuery();
            pageRequest.getResponderIds().stream()
                    .filter(Objects::nonNull)
                    .forEach(responderId -> nestedBoolQuery.should(QueryBuilders.termQuery("responders.personId", responderId)));
            boolQuery.must(QueryBuilders.nestedQuery("responders", nestedBoolQuery, ScoreMode.None));
        }

        SearchRequest searchRequest = new SearchRequest(apolloApplicationConfig.getAlertHubIncidentIndexName())
                .source(builder.query(boolQuery));
        try {
            SearchResponse response = restHighLevelClient.search(searchRequest, RequestOptions.DEFAULT);
            long total = response.getHits().getTotalHits().value;
            if (total >= 0) {
                List<IncidentInfoVO> resultList = new ArrayList<>();
                SearchHit[] hits = response.getHits().getHits();
                for (SearchHit hit : hits) {
                    IncidentSearchProperties isp = new IncidentSearchProperties(hit.getSourceAsMap());
                    resultList.add(isp.toIncidentInfo());
                }
                // 批量查询AI诊断报告状态
                if (!resultList.isEmpty()) {
                    try {
                        List<String> incidentIds = resultList.stream()
                                .map(IncidentInfoVO::getIncidentId)
                                .collect(Collectors.toList());
                        // Failure throws and falls into the catch below: the flag is left unset,
                        // exactly as when the Dubbo response was unsuccessful.
                        Map<String, Boolean> summaryMap = observationAiClient.getBatchSummary(incidentIds);
                        resultList.forEach(vo -> {
                            Boolean has = summaryMap.get(vo.getIncidentId());
                            vo.setHasAnalysisSummary(has != null && has);
                        });
                    } catch (Exception e) {
                        log.warn("batch check analysis summary failed", e);
                    }
                }
                return new BasePageData<>(total > (long) pageNo * pageSize, resultList, total);
            }
        } catch (IOException e) {
            log.error("search error, " + searchRequest.toString(), e);
        }

        return new BasePageData<>(false, Collections.emptyList(), 0L);
    }

    /**
     * 通过故障ID查询
     *
     * @param incidentIdList
     * @return
     */
    public List<IncidentInfoVO> listIncidents(List<String> incidentIdList) {
        if (CollectionUtils.isEmpty(incidentIdList)) {
            return Collections.emptyList();
        }

        LambdaQueryWrapper<HisIncidentPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(HisIncidentPO::getIncidentId, incidentIdList);

        List<HisIncidentPO> hisIncidentPOS = incidentMapper.selectList(queryWrapper);
        if (CollectionUtils.isEmpty(hisIncidentPOS)) {
            return Collections.emptyList();
        }
        return hisIncidentPOS.stream().map(this::convertToIncidentVO).collect(Collectors.toList());
    }

    private static void validateIncidentIds(String[] ids, String uid) throws BizException {
        if (ids == null || ids.length == 0) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "incidentIds should not be null or empty");
        }
        if (ids.length > 20) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "incidentIds should not be more than 20");
        }
        if (StringUtils.isBlank(uid)) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "invalid user " + uid);
        }
    }

    /**
     * 认领故障, 支持批量
     */
    @Transactional(rollbackFor = Exception.class)
    public void ack(String[] ids, String uid) throws BizException {
        validateIncidentIds(ids, uid);

        // 存在且未关闭的故障
        List<HisIncidentPO> incList = incidentMapper.selectList(new LambdaQueryWrapper<HisIncidentPO>()
                .in(HisIncidentPO::getIncidentId, Arrays.asList(ids))
                .ne(HisIncidentPO::getProgress, IncidentProgressEnum.CLOSED.getCode()));
        if (incList.isEmpty()) {
            return;
        }
        log.info("认领人:{},故障id:{}", uid, JSON.toJSONString(ids));
        // 已分派给 uid or 主动认领的故障
        Map<String, List<HisIncidentRespondersPO>> respoList = incidentRespondersService.list(new LambdaQueryWrapper<HisIncidentRespondersPO>()
                        .in(HisIncidentRespondersPO::getIncidentId, Arrays.asList(ids))
                        .eq(HisIncidentRespondersPO::getResponderId, uid)
        ).stream().collect(groupingBy(HisIncidentRespondersPO::getIncidentId));

        long nowSeconds = Instant.now().getEpochSecond();
        List<HisIncidentRespondersPO> saveOrUpdateResponderList = new ArrayList<>();
        List<HisIncidentPO> saveOrUpdateIncList = new ArrayList<>();

        for (HisIncidentPO inc : incList) {
            final String iid = inc.getIncidentId();
            if (respoList.containsKey(iid)) {
                // 分派或认领过的故障
                respoList.get(iid).forEach(resp -> {
                    if (resp.getAckAt() > 0) {
                        return;
                    }
                    resp.setAckAt(nowSeconds);
                    saveOrUpdateResponderList.add(resp);
                });
            } else {
                // 主动认领
                HisIncidentRespondersPO resp = new HisIncidentRespondersPO();
                resp.setIncidentId(iid);
                resp.setResponderId(uid);
                resp.setAckAt(nowSeconds);
                saveOrUpdateResponderList.add(resp);
            }

            //认领问题后，故障状态的缓存需要移除
            ActiveIncident activeIncident = cacheManager.getIncidentCacheInfo(inc.getGroupId(),inc.getIncidentId());
            log.info("activeIncident is :{}",JSON.toJSONString(activeIncident));
            if(activeIncident!=null) {
                activeIncident.setProgress(IncidentProgressEnum.PROCESSING.getCode());
                cacheManager.updateIncidentStat(activeIncident);
                log.info("更新故障缓存信息:{}",JSON.toJSONString(activeIncident));
            }

            if (inc.getAckTime() <= 0) {
                inc.setProgress("processing");
                inc.setAckTime(nowSeconds);
                saveOrUpdateIncList.add(inc);
            }
        }

        saveOrUpdateBatch(saveOrUpdateIncList);
        incidentRespondersService.saveOrUpdateBatch(saveOrUpdateResponderList);
        alertHubAsyncEsSyncService.syncIncidentsByIncidentIdsAsync(Arrays.asList(ids));

        for (HisIncidentRespondersPO resp : saveOrUpdateResponderList) {
            try {
                eventBus.publishEvent(AuditAck.toEvent(resp.getResponderId(), resp.getIncidentId()));
            } catch (Exception e) {
                log.error("Publish i_ack event failed, ", e);
            }
        }

    }

    @Transactional(rollbackFor = Exception.class)
    public void close(String[] ids, String uid, String opType) throws BizException {
        validateIncidentIds(ids, uid);
        log.info("关闭故障人:{},故障id:{}", uid, JSON.toJSONString(ids));
        List<HisIncidentPO> incList = incidentMapper.selectList(new LambdaQueryWrapper<HisIncidentPO>()
                .in(HisIncidentPO::getIncidentId, ids)
                .eq(HisIncidentPO::getCloseTime, 0));
        if (incList.isEmpty()) {
            return;
        }

        long nowSeconds = Instant.now().getEpochSecond();

        List<String> iids = new ArrayList<>();
        List<HisIncidentPO> updateLst = new ArrayList<>(incList.size());

        incList.forEach(inc -> {
            if (inc.getCloseTime() > 0) {
                return;
            }
            inc.setProgress(IncidentProgressEnum.CLOSED.getCode());
            inc.setCloserId(uid);
            inc.setCloseTime(nowSeconds);
            inc.setUpdateBy(uid);

            iids.add(inc.getIncidentId());
            updateLst.add(inc);
        });

        this.saveOrUpdateBatch(updateLst, 10);

        //系统关闭，则不更新
        if(!AlertDispatcherConstants.SYSTEM_CLOSE.equals(uid)) {
            for (String incident : ids) {
                HisIncidentRespondersPO updateParam = new HisIncidentRespondersPO();
                updateParam.setCloseAt(nowSeconds);
                LambdaUpdateWrapper<HisIncidentRespondersPO> updateWrapper = new LambdaUpdateWrapper<>();
                updateWrapper.eq(HisIncidentRespondersPO::getIncidentId,incident);
                updateWrapper.eq(HisIncidentRespondersPO::getResponderId,uid);
                incidentRespondersService.update(updateParam,updateWrapper);
            }
        }
        alertHubAsyncEsSyncService.syncIncidentsByIncidentIdsAsync(iids);

        updateLst.forEach(inc -> {
            try {
                ActiveIncident incident = cacheManager.getIncidentCacheInfo(inc.getGroupId(), inc.getIncidentId());
                if (incident != null) {
                    cacheManager.removeIncident(incident);
                }

            } catch (Exception e) {
                log.error("Remove incident cache failed", e);
            }
            try {
                eventBus.publishEvent(AuditRslv.toAuditRslvEvent(inc.getIncidentId(), uid, opType));
            } catch (Exception e) {
                log.error("Publish i_rslv event failed, ", e);
            }
        });

        // 关闭关联告警
        alertService.closeIncidentAlerts(iids, uid);

    }

    public Integer countAckTime(AlertAggregationReqBO alertAggregationReqBO) {
        return this.getBaseMapper().countAckTime(alertAggregationReqBO.getBizGroupIdList(),alertAggregationReqBO.getStartTime(),alertAggregationReqBO.getEndTime());
    }

    public Integer queryAckTimeByOffset(AlertAggregationReqBO alertAggregationReqBO){
        return this.getBaseMapper().queryAckTimeByOffset(alertAggregationReqBO.getBizGroupIdList(),alertAggregationReqBO.getStartTime(),alertAggregationReqBO.getEndTime(),alertAggregationReqBO.getOffset());
    }

    public Integer countCloseTime(AlertAggregationReqBO alertAggregationReqBO) {
        return this.getBaseMapper().countCloseTime(alertAggregationReqBO.getBizGroupIdList(),alertAggregationReqBO.getStartTime(),alertAggregationReqBO.getEndTime());
    }

    public Integer queryCloseTimeByOffset(AlertAggregationReqBO alertAggregationReqBO){
        return this.getBaseMapper().queryCloseTimeByOffset(alertAggregationReqBO.getBizGroupIdList(),alertAggregationReqBO.getStartTime(),alertAggregationReqBO.getEndTime(),alertAggregationReqBO.getOffset());
    }

    public Integer countRecordTime(AlertAggregationReqBO alertAggregationReqBO) {
        return this.getBaseMapper().countRecordTime(alertAggregationReqBO.getBizGroupIdList(),alertAggregationReqBO.getStartTime(),alertAggregationReqBO.getEndTime());
    }

    public Integer queryRecordTimeByOffset(AlertAggregationReqBO alertAggregationReqBO){
        return this.getBaseMapper().queryRecordTimeByOffset(alertAggregationReqBO.getBizGroupIdList(),alertAggregationReqBO.getStartTime(),alertAggregationReqBO.getEndTime(),alertAggregationReqBO.getOffset());
    }

    public HisIncidentDataRespBO queryAvgAndMaxAckTimeCost(AlertAggregationReqBO alertAggregationReqBO) {
        return this.getBaseMapper().queryAvgAndMaxAckTimeCost(alertAggregationReqBO.getBizGroupIdList(),alertAggregationReqBO.getStartTime(),alertAggregationReqBO.getEndTime());
    }

    public HisIncidentDataRespBO queryAvgAndMaxCloseTimeCost(AlertAggregationReqBO alertAggregationReqBO) {
        return this.getBaseMapper().queryAvgAndMaxCloseTimeCost(alertAggregationReqBO.getBizGroupIdList(),alertAggregationReqBO.getStartTime(),alertAggregationReqBO.getEndTime());
    }

    public HisIncidentDataRespBO queryAvgAndMaxDiscoverTimeCost(AlertAggregationReqBO alertAggregationReqBO) {
        return this.getBaseMapper().queryAvgAndMaxDiscoverTimeCost(alertAggregationReqBO.getBizGroupIdList(),alertAggregationReqBO.getStartTime(),alertAggregationReqBO.getEndTime());
    }

    public Integer countByGroupId(AlertAggregationReqBO alertAggregationReqBO) {
        String startTime = DateUtil.formatDate(new Date(Long.valueOf(alertAggregationReqBO.getStartTime() )));
        String endTime = DateUtil.formatDate(new Date(Long.valueOf(alertAggregationReqBO.getEndTime() )));
        LambdaQueryWrapper<HisIncidentPO> queryWrapper = new LambdaQueryWrapper<>();
        if(!alertAggregationReqBO.isAllGroupQuery() && CollectionUtils.isNotEmpty(alertAggregationReqBO.getBizGroupIdList())) {
            queryWrapper.in( HisIncidentPO::getGroupId,alertAggregationReqBO.getBizGroupIdList());
        }
        queryWrapper.between(HisIncidentPO::getCreateAt, startTime,endTime);
        return this.getBaseMapper().selectCount(queryWrapper);
    }


    private IncidentInfoVO convertToIncidentVO(HisIncidentPO po) {
        IncidentInfoVO vo = new IncidentInfoVO();
        vo.setIncidentId(po.getIncidentId());
        vo.setGroupId(po.getGroupId());
        vo.setGroupName(po.getGroupName());
        vo.setDatasourceId(po.getDatasourceId());
        vo.setTitle(po.getTitle());
        vo.setDescription(po.getDescription());
        vo.setHash(po.getHash());

        // TODO 这里一会 code 一会 value 有点绕
        vo.setStatus(StatusEnum.getByValue(po.getStatus()).getCode());
        vo.setSeverity(StatusEnum.getByValue(po.getSeverity()).getCode());
        vo.setProgress(po.getProgress());

        vo.setRootCause(po.getRootCause());
        vo.setImpact(po.getImpact());
        vo.setResolution(po.getResolution());

        vo.setStartTime(po.getStartTime());
        vo.setLastTime(po.getLastTime());
//        vo.setRecoverTime(po.getRecoverTime());
        vo.setCloseTime(po.getCloseTime());
        vo.setAckTime(po.getAckTime());

        vo.setSnoozedBefore(po.getSnoozedBefore());
        if (po.getSnoozedBefore() != null && po.getSnoozedBefore() > 0) {
            long nowSeconds = Instant.now().getEpochSecond();
            vo.setSnoozed(po.getSnoozedBefore() > nowSeconds);
        }

        vo.setCreatorId(po.getCreatorId());
        vo.setCloserId(po.getCloserId());

        // TODO responders 和 分派对象需要从林浩那边取
//        vo.setAssignedTo();

//        vo.setDatasourceType("");
        vo.setAlertCnt(po.getAlertCnt());
        vo.setAggMode(po.getAggrMode());

        // 故障标签
        if (StringUtils.isNotBlank(po.getLabels())) {
            try {
                Map<String, String> labels = JsonUtils.toObject(po.getLabels(), new TypeReference<Map<String, String>>() {});
                vo.setLabels(labels);
            } catch (Exception e) {
                log.error("convert labels failed", e);
            }
        }

        // 告警指标详情信息转换
        if (Strings.isNotEmpty(po.getEventMetricInfoJson())) {
            List<N9eAlertRsp.EventMetricInfo> infos = JsonUtils.toList(po.getEventMetricInfoJson(), N9eAlertRsp.EventMetricInfo.class);
            if (CollectionUtils.isNotEmpty(infos)){
                infos.sort(Comparator.comparing(N9eAlertRsp.EventMetricInfo::getMainMetric).reversed());
                vo.setEventMetricInfos(infos);
                // 修改tag中的promql
                Optional<N9eAlertRsp.EventMetricInfo> metricInfoOptional = infos.stream().filter(info -> info.getMainMetric().equals(1)).findAny();
                metricInfoOptional.ifPresent(eventMetricInfo -> vo.getLabels().put("prom_ql", eventMetricInfo.getMetricQl()));
            }
        }else{
            // 如果为空，补充一条metricInfo，保证有ql查询
            String promQl = vo.getLabels().get("prom_ql");
            if (Strings.isNotEmpty(promQl)){
                N9eAlertRsp.EventMetricInfo metricInfo = new N9eAlertRsp.EventMetricInfo();
                metricInfo.setMetricQl(promQl);
                metricInfo.setMetricName("指标数据");
                metricInfo.setDescribe(vo.getTitle());
                vo.setEventMetricInfos(Collections.singletonList(metricInfo));
            }
        }
        vo.setEventBeginTime(po.getEventBeginTime());

        return vo;
    }

    public boolean existsIncident(long gid, String iid) {
        int cnt = incidentMapper.selectCount(new LambdaQueryWrapper<HisIncidentPO>()
                .eq(HisIncidentPO::getGroupId, gid)
                .eq(HisIncidentPO::getIncidentId, iid));
        return cnt > 0;
    }

    // 测试用
    public HisIncidentPO findIncidentById(String iid) {
        return incidentMapper.selectOne(new LambdaQueryWrapper<HisIncidentPO>()
                .eq(HisIncidentPO::getIncidentId, iid));
    }

    // save new incident
    public void saveIncident(ActiveIncident incident) {
        HisIncidentPO po = new HisIncidentPO();
        po.setIncidentId(incident.getIncidentId());
        po.setGroupId(incident.getGroupId());
        po.setGroupName(incident.getGroupName());
        po.setDatasourceId(incident.getDatasourceId());
        po.setTitle(incident.getTitle());
        po.setDescription(incident.getDescription());
        po.setHash(incident.getHash());
        StatusEnum severity = StatusEnum.getByCode(incident.getSeverity());
        if (severity != null) {
            po.setSeverity(severity.getVal());
        } else {
            po.setSeverity(StatusEnum.INFO.getVal());
        }

        StatusEnum status = StatusEnum.getByCode(incident.getStatus());
        if (status != null) {
            po.setStatus(status.getVal());
        } else {
            po.setStatus(StatusEnum.INFO.getVal());
        }

        po.setRootCause(incident.getRootCause());
        po.setImpact(incident.getImpact());
        po.setResolution(incident.getResolution());
        po.setProgress(incident.getProgress());
        po.setStartTime(incident.getStartTime());
        po.setLastTime(incident.getLastTime());
        po.setAlertCnt(incident.getAlertCnt());
        po.setAggrMode(incident.getAggMode());
        po.setEventMetricInfoJson(incident.getEventMetricInfoJson());
        po.setEventBeginTime(incident.getEventBeginTime());

        if (incident.getLabels() != null) {
            po.setLabels(JsonUtils.toString(incident.getLabels()));
        }
        po.setCreatorId(incident.getCreator());
        po.setDetailUrl(incident.getDetailUrl());

        int effectsRows = incidentMapper.insert(po);
        if (effectsRows > 0) {
            alertHubAsyncEsSyncService.syncIncidentByIncidentIdAsync(po.getIncidentId());
            cacheManager.storeIncident(incident);
            //触发新故障事件发布
            eventBus.publishEvent(IncidentTriggeredEvent.toIncidentEvent(incident));
        }
    }

    private ActiveIncident recoverIncident(String iid, long recoverTime) throws BizException {
        // status & progress & recoverTime & closeTime
        HisIncidentPO entity = incidentMapper.selectOne(new LambdaQueryWrapper<HisIncidentPO>()
                .eq(HisIncidentPO::getIncidentId, iid));
        if (entity == null) {
            throw new BizException(ErrorCode.SERVER_INTERNAL_ERROR, "entity is not exits by id " + iid);
        }

        recoverTime = recoverTime == 0 ? Instant.now().getEpochSecond() : recoverTime;
        entity.setRecoverTime(recoverTime);
        entity.setCloseTime(recoverTime);
        entity.setStatus(StatusEnum.OK.getVal());   // 人为关闭的故障状态不会恢复
        entity.setProgress(IncidentProgressEnum.CLOSED.getCode());

        int effectRows = incidentMapper.updateById(entity);
        try {
            if (effectRows > 0) {
                alertHubAsyncEsSyncService.syncIncidentByIncidentIdAsync(iid);
                ActiveIncident incident = cacheManager.getIncidentCacheInfo(entity.getGroupId(), iid);
                if (incident != null) {
                    cacheManager.removeIncident(incident);
                }
            }
        } catch (Exception e) {
            log.error("recover incident failed", e);
        }

        return convertPO2ActiveIncident(entity);
    }

    private ActiveIncident convertPO2ActiveIncident(HisIncidentPO po) {
        ActiveIncident incident = new ActiveIncident();

        incident.setIncidentId(po.getIncidentId());
        incident.setTitle(po.getTitle());
        incident.setDescription(po.getDescription());
        incident.setHash(po.getHash());

        // Critical 2:Warning 3:Info
        StatusEnum severityEnum = StatusEnum.getByValue(po.getSeverity());
        incident.setSeverity(severityEnum.getCode());
        // 1:Critical 2:Warning 3:Info, 0: Ok
        StatusEnum statusEnum = StatusEnum.getByValue(po.getStatus());
        if (statusEnum != null) {
            incident.setStatus(statusEnum.getCode());
        }

        // triggered, processing, closed
        incident.setProgress(po.getProgress());
        incident.setStartTime(po.getStartTime());
        incident.setLastTime(po.getLastTime());
        incident.setRecoverTime(po.getRecoverTime());
        incident.setCloseTime(po.getCloseTime());

        incident.setGroupId(po.getGroupId());
        incident.setGroupName(po.getGroupName());
        incident.setDatasourceId(po.getDatasourceId());

        incident.setAlertCnt(po.getAlertCnt());
        incident.setSnoozedBefore(po.getSnoozedBefore());

        // 故障标签
        if (StringUtils.isNotBlank(po.getLabels())) {
            try {
                Map<String, String> labels = JsonUtils.toObject(po.getLabels(), new TypeReference<Map<String, String>>() {});
                incident.setLabels(labels);
            } catch (Exception e) {
                log.error("convert labels failed", e);
            }
        }

        incident.setAggMode(po.getAggrMode());

        return incident;
    }

    /**
     * 聚合新的告警事件到当前故障
     * - 更新DB告警关联故障id
     * - 更新 lastTime & alertCnt
     * - 更新故障关联告警缓存
     * - 更新故障关联告警指纹 (用作恢复) & 告警指纹索引
     */
    public void mergeAlertToIncident(AlertEvent alert, ActiveIncident incident) throws BizException {
        final long gid = incident.getGroupId();
        final String iid = incident.getIncidentId();
        boolean b = alertService.updateRefIncidentId(gid, alert.getAlertId(), iid, alert);
        if (b) {
            cacheManager.mergeAlertToIncident(iid, alert.getHash());
        }

        HisIncidentPO entity = incidentMapper.selectOne(new LambdaQueryWrapper<HisIncidentPO>()
                .eq(HisIncidentPO::getGroupId, gid)
                .eq(HisIncidentPO::getIncidentId, iid));
        if (entity == null) {
            throw new BizException(
                    ErrorCode.SERVER_INTERNAL_ERROR, "incident not found, group id = " + gid + ", incident id = " + iid);
        }

        long alertCnt = entity.getAlertCnt();
        entity.setAlertCnt(++alertCnt);
        entity.setLastTime(alert.getLastTime());

        int effectRows = incidentMapper.updateById(entity);
        if (effectRows > 0) {
            alertHubAsyncEsSyncService.syncIncidentByIncidentIdAsync(iid);
            // update cache
            incident.setAlertCnt(entity.getAlertCnt());
            incident.setLastTime(entity.getLastTime());

            cacheManager.updateIncidentStat(incident);
        }
    }

    public void updateLastAlertTime(AlertEvent alert, ActiveIncident incident) {
        incident.setLastTime(alert.getLastTime());
        cacheManager.updateIncidentStat(incident);
    }

    /**
     * 故障逐步恢复处理
     */
    public void tryRecover(AlertEvent recoverEvent) throws BizException {
        final String aid = recoverEvent.getAlertId();
        final String hash = recoverEvent.getHash();

        HisAlertPO entity = alertService.findAlertById(aid);
        if (entity == null) {
            log.error("alert not found with id " + aid);
            return;
        }

        final String iid = entity.getIncidentId();

        // 关联告警恢复时, 检测关联活跃告警个数, 如果为 0 则自动恢复
        // 从incident_hash中移除
        boolean removed = cacheManager.removeAlertFromIncident(iid, hash);
        if (!removed) {
            return;
        }

        int hashesCnt = cacheManager.countTriggeringAlerts(iid);
        if (hashesCnt == 0) {
            ActiveIncident incident = recoverIncident(iid, recoverEvent.getRecoverTime());
            // 故障恢复通知
            eventBus.publishEvent(IncidentRecoverEvent.toRecoverEvent(incident));
        }
    }

    /**
     * 获取故障下的告警信息
     *
     * @param req
     * @return
     */
    public Page<IncidentAlertVO> listByIncident(IncidentAlertReq req) throws BizException {
        Page<IncidentAlertVO> rtPage = new Page<>();
        if (req == null || StringUtils.isBlank(req.getIncidentid())) {
            return rtPage;
        }
        // 通过故障ID查询故障
        IncidentInfoVO incidentInfo = this.getIncidentInfo(req.getIncidentid());
        if (incidentInfo == null) {
            return rtPage;
        }
        // 返回结果
        String incidentId = incidentInfo.getIncidentId();
        // 通过故障ID查询告警信息
        Page<AlertInfoVO> hisAlertPage = alertService.listAlertByIid(incidentId, req);
        BeanUtils.copyProperties(hisAlertPage, rtPage);
        List<AlertInfoVO> alertInfoList = hisAlertPage.getRecords();
        if (CollectionUtils.isEmpty(alertInfoList)) {
            return rtPage;
        }
        List<IncidentAlertVO> list = new ArrayList<>();
        for (AlertInfoVO hisAlertPO : alertInfoList) {
            // 关联故障
            IncidentAlertVO incidentAlertVO = new IncidentAlertVO();
            incidentAlertVO.setIncident(incidentInfo);
            list.add(incidentAlertVO);
            // 关联事件
            incidentAlertVO.build(hisAlertPO);
        }
        rtPage.setRecords(list);
        return rtPage;
    }

    // 基于ID边界的分页查询
    public List<HisIncidentPO> listBetweenId(Long minId, Long maxId, int size) {
        if (minId == null || maxId == null || minId >= maxId) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<HisIncidentPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.gt(HisIncidentPO::getId, minId)
                .le(HisIncidentPO::getId, maxId)
                .orderByAsc(HisIncidentPO::getId)
                .last("LIMIT " + size);
        return this.getBaseMapper().selectList(queryWrapper);
    }
    
    // 根据日期获取最大主键
    public Long getMaxIdBeforeDayGap(int dayGap) {
        LocalDateTime thresholdTime = LocalDateTime.now().minusDays(dayGap);
        // 直接调用 Mapper 的 MAX(id) 方法，性能更优
        Long maxId = this.getBaseMapper().selectMaxIdByCreateAtBefore(
                Date.from(thresholdTime.atZone(ZoneId.systemDefault()).toInstant()));
        return maxId != null ? maxId : 0L;
    }


    @Transactional(rollbackFor = Exception.class)
    public void batchWakeOrSnoozed(String[] iids, int minutes) throws BizException {
        if (iids == null || iids.length == 0) {
            return;
        }
        long nowSeconds = Instant.now().getEpochSecond();
        int snoozedMinutes = Math.max(Math.min(minutes, MAX_SNOOZED_MINUTES), 0);

        LambdaQueryWrapper<HisIncidentPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(HisIncidentPO::getIncidentId, Arrays.asList(iids));

        List<HisIncidentPO> incList = incidentMapper.selectList(queryWrapper);

        long snoozedBefore = snoozedMinutes == 0 ? 0 : nowSeconds + snoozedMinutes * 60;
        incList.forEach(inc -> inc.setSnoozedBefore(snoozedBefore));

        this.saveOrUpdateBatch(incList);
        alertHubAsyncEsSyncService.syncIncidentsByIncidentIdsAsync(Arrays.asList(iids));

        final String uid = UserUtil.getUsername();
        incList.forEach(inc -> {
            try {
                cacheManager.snoozedBefore(inc.getGroupId(), inc.getIncidentId(), inc.getSnoozedBefore());
                OperateAuditEvent event;
                if (inc.getSnoozedBefore() == 0) {
                    event = AuditWake.toEvent(uid, inc.getIncidentId());
                } else {
                    event = AuditSnooze.toEvent(uid, inc.getIncidentId(), minutes);
                }
                eventBus.publishEvent(event);
            } catch (Exception e) {
                log.error("Update snoozed time error, incidentId = " + inc.getIncidentId() +
                        ", snoozedBefore = " + inc.getSnoozedBefore(), e);
            }
        });

    }

    private static class IncidentSearchProperties {

        private static final Logger log = LoggerFactory.getLogger(IncidentSearchProperties.class);

        public static final String INCIDENT_ID          = "incidentId";
        public static final String HASH                 = "hash";
        public static final String TITLE                = "title";
        public static final String DESCRIPTION          = "description";
        public static final String ROOT_CAUSE           = "rootCause";
        public static final String IMPACT               = "impact";
        public static final String RESOLUTION           = "resolution";
        public static final String SEVERITY             = "severity";
        public static final String STATUS               = "status";
        public static final String ALERT_CNT            = "alertCnt";
        public static final String GROUP_ID             = "groupId";
        public static final String GROUP_NAME           = "groupName";
        public static final String DATASOURCE_ID        = "datasourceId";
        public static final String DATASOURCE_NAME      = "datasourceName";
        public static final String PROGRESS             = "progress";
        public static final String AGG_MODE             = "aggMode";
        public static final String START_TIME           = "startTime";
        public static final String LAST_TIME            = "lastTime";
        public static final String RECOVER_TIME         = "recoverTime";
        public static final String CLOSE_TIME           = "closeTime";
        public static final String SNOOZED_BEFORE       = "snoozedBefore";
        public static final String CREATOR_ID           = "creatorId";
        public static final String CLOSER_ID            = "closerId";
        public static final String LABELS               = "labels";
        public static final String LABELS_KEY           = "key";
        public static final String LABELS_labelType     = "labelType";
        public static final String LABELS_VAL           = "val";
        public static final String RESPONDERS           = "responders";

        private final Map<String, Object> properties = new HashMap<>();

        public IncidentSearchProperties(Map<String, Object> source) {
            if (source != null) {
                properties.putAll(source);
            }
        }

        public String getIncidentId() { return getString(INCIDENT_ID); }
        public String getHash() { return getString(HASH); }
        public String getTitle() { return getString(TITLE); }
        public String getDescription() { return getString(DESCRIPTION); }
        public String getRootCause() { return getString(ROOT_CAUSE); }
        public String getImpact() { return getString(IMPACT); }
        public String getResolution() { return getString(RESOLUTION); }

        public String getSeverity() {
            if (properties.get(SEVERITY) == null) {
                return StatusEnum.WARNING.getCode();
            }
            StatusEnum severityCode = StatusEnum.getByValue((int) properties.get(SEVERITY));
            return severityCode.getCode();
        }

        public String getStatus() {
            if (properties.get(STATUS) == null) {
                return StatusEnum.WARNING.getCode();
            }
            StatusEnum severityCode = StatusEnum.getByValue((int) properties.get(STATUS));
            return severityCode.getCode();
        }

        public int getAlertCnt() {
            if (properties.get(ALERT_CNT) == null) {
                return 0;
            }
            try {
                return (int) properties.get(ALERT_CNT);
            } catch (Exception e) {
                log.error("Cast incident properties[" + ALERT_CNT + "]  from ES error, expect int, actual = " + properties.get(ALERT_CNT), e);
                return 0;
            }
        }

        public long getGroupId() {
            return getLong(GROUP_ID);
        }

        public String getGroupName() {
            return getString(GROUP_NAME);
        }

        public long getDatasourceId() {
            return getLong(DATASOURCE_ID);
        }

        public String getDatasourceName() {
            return getString(DATASOURCE_NAME);
        }

        public String getProgress() {
            return getString(PROGRESS);
        }

        public String getAggMode() {
            return getString(AGG_MODE);
        }

        public long getStartTime() {
            return getLong(START_TIME);
        }

        public long getLastTime() {
            return getLong(LAST_TIME);
        }

        public long getRecoverTime() {
            return getLong(RECOVER_TIME);
        }

        public long getCloseTime() {
            return getLong(CLOSE_TIME);
        }

        public long getSnoozedBefore() {
            return getLong(SNOOZED_BEFORE);
        }

        public String getCreatorId() {
            return getString(CREATOR_ID);
        }

        public String getCloserId() {
            return getString(CLOSER_ID);
        }

        public Map<String, String> getLabels() {
            if (properties.get(LABELS) == null) {
                return Collections.emptyMap();
            }

            Object labelData = properties.get(LABELS);
            if (!(labelData instanceof List<?>)) {
                return Collections.emptyMap();
            }

            Map<String, String> result = new HashMap<>();
            List<Map<String, Object>> labels = (List<Map<String, Object>>) labelData;

            for (Map<String, Object> label : labels) {
                String key = (String) label.get(LABELS_KEY);
                String val = (String) label.get(LABELS_VAL);
                if (StringUtils.isNotBlank(key) && StringUtils.isNotBlank(val)) {
                    result.put(key, val);
                }
            }

            return result;
        }

        @SuppressWarnings("unchecked")
        public List<IncidentInfoVO.Responder> getResponders() {
            if (properties.get(RESPONDERS) == null) {
                return Collections.emptyList();
            }

            Object responderData = properties.get(RESPONDERS);
            if (!(responderData instanceof List<?>)) {
                return Collections.emptyList();
            }

            List<IncidentInfoVO.Responder> result = new ArrayList<>();
            List<Map<String, Object>> responders = (List<Map<String, Object>>) responderData;

            for (Map<String, Object> responder : responders) {
                Object personIdVal = responder.get("personId");
                if (Objects.isNull(personIdVal) || StringUtils.isBlank(personIdVal.toString())) {
                    continue;
                }
                String personId = (String) responder.get("personId");

                Object ackAtVal = responder.get("ackAt");
                long ackAt = 0L;
                try {
                    ackAt = Objects.nonNull(ackAtVal) ? (Long) ackAtVal : 0L;
                } catch (Exception ignored) {}

                Object assignedAtVal = responder.get("ackAt");
                long assignedAt = 0L;
                try {
                    assignedAt = Objects.nonNull(assignedAtVal) ? (long) assignedAtVal : 0L;
                } catch (Exception ignored) {}

                result.add(new IncidentInfoVO.Responder(personId, ackAt, assignedAt));
            }

            return result;
        }

        private long getLong(String key) {
            if (properties.get(key) == null) {
                return 0L;
            }
            try {
                Object val = properties.get(key);
                if (val instanceof Long) {
                    return (long) val;
                }
                if (val instanceof Integer) {
                    return ((Integer) val).longValue();
                }
                if (val instanceof String) {
                    return Long.parseLong((String) val);
                }
                return 0L;
            } catch (Exception e) {
                log.error("Cast incident properties[" + key + "]  from ES error, expect long, actual = " + properties.get(key), e);
                return 0L;
            }
        }

        private String getString(String key) {
            if (properties.get(key) == null) {
                return null;
            }
            return String.valueOf(properties.get(key));
        }

        public IncidentInfoVO toIncidentInfo() {

            IncidentInfoVO vo = new IncidentInfoVO();
            vo.setIncidentId(this.getIncidentId());
            vo.setGroupId(this.getGroupId());
            vo.setGroupName(this.getGroupName());
            vo.setDatasourceId(this.getDatasourceId());
            vo.setTitle(this.getTitle());
            vo.setDescription(this.getDescription());
            vo.setHash(this.getHash());

            vo.setStatus(this.getStatus());
            vo.setSeverity(this.getSeverity());
            vo.setProgress(this.getProgress());

            vo.setRootCause(this.getRootCause());
            vo.setImpact(this.getImpact());
            vo.setResolution(this.getResolution());

            vo.setStartTime(this.getStartTime());
            vo.setLastTime(this.getLastTime());
//            vo.setRecoverTime(po.getRecoverTime());

            vo.setCloseTime(this.getCloseTime());
//            vo.setAckTime(this.get);
            vo.setSnoozedBefore(this.getSnoozedBefore());
            if (this.getSnoozedBefore() > 0) {
                vo.setSnoozed(this.getSnoozedBefore() > Instant.now().getEpochSecond());
            }

            vo.setCreatorId(this.getCreatorId());
            vo.setCloserId(this.getCloserId());

            // TODO responders 和 分派对象需要从林浩那边取
//        vo.setAssignedTo();

//        vo.setDatasourceType("");
            vo.setAlertCnt((long) this.getAlertCnt());
            vo.setAggMode(this.getAggMode());
            vo.setLabels(this.getLabels());

            vo.setResponders(this.getResponders());

            return vo;
        }

    }

    public String genMockIncidentJson(GenMockIncidentReq req) throws BizException {
        String mockIncidentJson = apolloApplicationConfig.getNotifyMockIncidentJson();
        try {
            // Was nimbus JSONObjectUtils/JSONObject: only used to read a mock payload from
            // config. Parsed with the project's own JsonUtils to avoid a JOSE dependency
            // that otherwise exists only for this call.
            Map<String, Object> mockIncidentMap = JsonUtils.toObject(mockIncidentJson,
                    new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
            if (Objects.isNull(mockIncidentMap)) {
                return "";
            }
            Object labelsObj = mockIncidentMap.get("labels");
            Map<String, String> incidentLabels;
            if (Objects.isNull(labelsObj)) {
                incidentLabels = new HashMap<>();
            }else {
                incidentLabels = JsonUtils.toObject(labelsObj.toString(), new TypeReference<Map<String, String>>() {});
            }

            if (Objects.isNull(incidentLabels)) {
                return "";
            }

            if (Objects.nonNull(req.getLabelGroups())){
                for (String label : req.getLabelGroups()) {
                    incidentLabels.put(label, String.format("%s-mock", label));
                }
            }
            mockIncidentMap.put("labels", incidentLabels);

            ObjectMapper objectMapper = new ObjectMapper();
            objectMapper.enable(SerializationFeature.INDENT_OUTPUT);
            return objectMapper.writeValueAsString(mockIncidentMap);
        }catch (Exception e){
            log.error("genMockIncidentJson exception : {}", e.getMessage());
        }
        return "";
    }
}
