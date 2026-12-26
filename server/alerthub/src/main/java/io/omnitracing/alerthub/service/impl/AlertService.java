package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.common.bo.req.AlertAggregationReqBO;
import io.omnitracing.alerthub.common.bo.resp.HisIncidentDataRespBO;
import io.omnitracing.alerthub.common.enums.IncidentProgressEnum;
import io.omnitracing.alerthub.common.enums.SeverityEnum;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.exception.ErrorCode;
import io.omnitracing.alerthub.repository.domain.AlertEventPO;
import io.omnitracing.alerthub.repository.domain.HisAlertPO;
import io.omnitracing.alerthub.repository.mapper.HisAlertMapper;
import io.omnitracing.alerthub.service.AlertEventService;
import io.omnitracing.alerthub.service.AlertHubAsyncEsSyncService;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.web.controller.req.AlertReq;
import io.omnitracing.alerthub.web.controller.req.N9eAlertRsp;
import io.omnitracing.alerthub.web.controller.req.PageQuery;
import io.omnitracing.alerthub.web.controller.resp.AlertEventVO;
import io.omnitracing.alerthub.web.controller.resp.AlertInfoVO;
import io.omnitracing.alerthub.web.controller.resp.IncidentInfoVO;
import io.omnitracing.alerthub.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import javax.annotation.Resource;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
public class AlertService extends ServiceImpl<HisAlertMapper, HisAlertPO> {

    @Autowired
    private HisAlertMapper alertMapper;

    @Autowired
    private AlertEventService alertEventService;

    @Autowired
    private AlertHubAsyncEsSyncService alertHubAsyncEsSyncService;

    @Resource
    private IncidentService incidentService;

    /**
     * 统计mttd指标
     *
     * @param alertAggregationReqBO
     * @return
     */
    public HisIncidentDataRespBO queryAvgAndMaxDiscoverTimeCost(AlertAggregationReqBO alertAggregationReqBO) {
        return this.getBaseMapper().queryAvgAndMaxDiscoverTimeCost(alertAggregationReqBO.getBizGroupIdList(), alertAggregationReqBO.getStartTime(), alertAggregationReqBO.getEndTime());
    }

    /**
     * 插入告警
     *
     * @param hisAlert
     */
    public void insert(HisAlertPO hisAlert) {
        alertMapper.insert(hisAlert);
    }

    public boolean existsIncidentRef(long groupId, String alertId, String incidentId) {
        int total = alertMapper.selectCount(new LambdaQueryWrapper<HisAlertPO>()
                .eq(HisAlertPO::getGroupId, groupId)
                .eq(HisAlertPO::getAlertId, alertId)
                .eq(HisAlertPO::getIncidentId, incidentId));
        return total > 0;
    }

    public boolean updateRefIncidentId(long gid, String aid, String iid, AlertEvent alertEvent) throws BizException {
        HisAlertPO entity = alertMapper.selectOne(new LambdaQueryWrapper<HisAlertPO>()
                .eq(HisAlertPO::getGroupId, gid)
                .eq(HisAlertPO::getAlertId, aid));
        if (entity == null) {
            throw new BizException(ErrorCode.SERVER_INTERNAL_ERROR, "");
        }
        // 已经关联了其他故障ID, 重新生成新的alert，并修改event关联的alert_id
        if (StringUtils.isNotBlank(entity.getIncidentId()) && !iid.equals(entity.getIncidentId())) {
            log.info("updateRefIncidentId insert alert alertEvent={}, incidentId = {}", alertEvent, iid);
            // 插入alert
            HisAlertPO insert = alertEvent.toHisAlertPo();
            insert.setIncidentId(iid);
            this.insert(insert);
            // 告警事件关联
            AlertEventPO alertEventPO = new AlertEventPO();
            alertEventPO.setId(alertEvent.getId());
            alertEventPO.setAlertId(insert.getAlertId());
            alertEventService.updateById(alertEventPO);
            alertHubAsyncEsSyncService.syncAlertEventByIdAsync(alertEventPO.getId());
            return true;
        }
        entity.setIncidentId(iid);
        int effectRows = alertMapper.updateById(entity);
        return effectRows > 0;
    }


    public HisAlertPO findAlertById(String alertId) {
        HisAlertPO entity = alertMapper.selectOne(new LambdaQueryWrapper<HisAlertPO>()
                .eq(HisAlertPO::getAlertId, alertId));
        return entity;
    }

    /**
     * 通过故障ID查询
     *
     * @param incidentId
     * @param pageQuery
     * @return
     */
    public Page<AlertInfoVO> listAlertByIid(String incidentId, PageQuery pageQuery) {
        if (StringUtils.isBlank(incidentId)) {
            return null;
        }
        Page<HisAlertPO> page = alertMapper.selectPage(new Page<>(pageQuery.getPageNo(), pageQuery.getPageSize()),
                new LambdaQueryWrapper<HisAlertPO>()
                        .eq(HisAlertPO::getIncidentId, incidentId)
                        .orderByDesc(HisAlertPO::getId));
        // 返回值
        Page<AlertInfoVO> rtPage = new Page<>();
        BeanUtils.copyProperties(page, rtPage);
        List<AlertInfoVO> list = fillEvent(page);
        rtPage.setRecords(list);
        return rtPage;
    }


    @Transactional
    public void closeIncidentAlerts(List<String> iids, String uid) {

        List<HisAlertPO> pos = alertMapper.selectList(new LambdaQueryWrapper<HisAlertPO>()
                .in(HisAlertPO::getIncidentId, iids)
                .eq(HisAlertPO::getCloseTime, 0));

        pos.forEach(po -> {
            po.setProgress(IncidentProgressEnum.CLOSED.getCode());
            po.setCloseTime(Instant.now().getEpochSecond());
            po.setUpdateBy(uid);
        });

        this.saveOrUpdateBatch(pos, 20);
    }

    /**
     * 通过alert id 查询告警信息
     *
     * @param alertId
     * @return
     */
    public AlertInfoVO getInfoByAlertId(String alertId) {
        if (StringUtils.isBlank(alertId)) {
            return null;
        }
        HisAlertPO hisAlertPO = this.findAlertById(alertId);
        if (hisAlertPO == null) {
            return null;
        }
        // 告警事件
        List<AlertEventVO> events = alertEventService.listEventByAlertId(Collections.singletonList(alertId));
        // 告警故障
        IncidentInfoVO incidentInfo = null;
        if (StringUtils.isNoneBlank(hisAlertPO.getIncidentId())) {
            try {
                incidentInfo = incidentService.getIncidentInfo(hisAlertPO.getIncidentId());
            } catch (Exception e) {
                log.error("getIncidentInfo error , hisAlertPO = {}, e={}", hisAlertPO, e);
            }
        }
        return getAlertInfoVO(hisAlertPO, events, incidentInfo);
    }

    /**
     * 分页查询
     *
     * @param req
     * @return
     */
    public Page<AlertInfoVO> listByPage(AlertReq req) {
        if (req == null) {
            return null;
        }
        SeverityEnum severityEnum = SeverityEnum.getByCode(req.getSeverity());
        Page<HisAlertPO> page = this.page(new Page<>(req.getPageNo(), req.getPageSize()), new LambdaQueryWrapper<HisAlertPO>()
                        .eq(severityEnum != null, HisAlertPO::getSeverity, severityEnum == null ? 0 : severityEnum.getVal())
                        .eq(StringUtils.isNotBlank(req.getTitle()), HisAlertPO::getTitle, req.getTitle())
                        .in(!CollectionUtils.isEmpty(req.getAlertids()), HisAlertPO::getAlertId, req.getAlertids())
                        .in(!CollectionUtils.isEmpty(req.getDataSourceids()), HisAlertPO::getDatasourceId, req.getDataSourceids())
                        .eq(StringUtils.isNotBlank(req.getProgress()), HisAlertPO::getProgress, req.getProgress())
                        .between(req.getEndTime() > 0 && req.getStartTime() > 0, HisAlertPO::getCreateAt, req.getStartTime(), req.getEndTime())
//                .orderByDesc(req.isAsc(), HisAlertPO::getId)
                        .orderByDesc(HisAlertPO::getId)
        );
        Page<AlertInfoVO> alertInfoPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<AlertInfoVO> list = fillEvent(page);
        alertInfoPage.setRecords(list);
        return alertInfoPage;
    }

    /**
     * 通过hash查询
     *
     * @param groupId
     * @param hash
     * @return
     */
    public List<HisAlertPO> findAlertByHash(Long groupId, String hash) {
        return this.list(new LambdaQueryWrapper<HisAlertPO>()
                        .eq(HisAlertPO::getGroupId, groupId)
                        .eq(HisAlertPO::getHash, hash)
//                .ne(HisAlertPO::getStatus, StatusEnum.OK.getVal()) // 拿未恢复的
                        .orderByDesc(HisAlertPO::getId)
                        .last(" limit 1")
        );
    }

    /**
     * 填充alert、event
     *
     * @param page
     * @return
     */
    private List<AlertInfoVO> fillEvent(Page<HisAlertPO> page) {
        if (page.getRecords() == null) {
            return null;
        }
        Set<String> alertIdSet = page.getRecords().stream().map(HisAlertPO::getAlertId).collect(Collectors.toSet());
        // 告警事件
        List<AlertEventVO> alertEventList = alertEventService.listEventByAlertId(new ArrayList<>(alertIdSet));
        Map<String, List<AlertEventVO>> eventMap = new HashMap<>();
        // 告警事件跟告警ID映射
        if (alertEventList != null) {
            eventMap = alertEventList.stream().collect(Collectors.groupingBy(AlertEventVO::getAlertId));
        }
        // 故障
        Set<String> incidentIdSet = page.getRecords().stream().map(HisAlertPO::getIncidentId).collect(Collectors.toSet());
        List<IncidentInfoVO> incidentInfoVOS = incidentService.listIncidents(new ArrayList<>(incidentIdSet));
        Map<String, IncidentInfoVO> incidentMap = new HashMap<>();
        if (incidentInfoVOS != null) {
            incidentMap = incidentInfoVOS.stream().collect(Collectors.toMap(IncidentInfoVO::getIncidentId, o -> o));
        }
        // 组装返回值
        List<AlertInfoVO> list = new ArrayList<>();
        for (HisAlertPO hisAlertPO : page.getRecords()) {
            list.add(getAlertInfoVO(hisAlertPO, eventMap.get(hisAlertPO.getAlertId()), incidentMap.get(hisAlertPO.getAlertId())));
        }
        return list;
    }

    /**
     * po转vo
     *
     * @param hisAlertPO
     * @param events
     * @param incidentInfo
     * @return
     */
    private AlertInfoVO getAlertInfoVO(HisAlertPO hisAlertPO, List<AlertEventVO> events, IncidentInfoVO incidentInfo) {
        AlertInfoVO vo = new AlertInfoVO();
        BeanUtils.copyProperties(hisAlertPO, vo);
        // 转义label
        vo.setLabels(JsonUtils.toMap(hisAlertPO.getLabels(), String.class, String.class));
        // 转义状态值
        StatusEnum statusEnum = StatusEnum.getByValue(hisAlertPO.getStatus());
        SeverityEnum severityEnum = SeverityEnum.getByValue(hisAlertPO.getSeverity());
        vo.setStatus(statusEnum == null ? null : statusEnum.getCode());
        vo.setSeverity(severityEnum == null ? null : severityEnum.getCode());
        // 告警事件
        if (events != null) {
            events.sort(Comparator.comparing(AlertEventVO::getEventTime).reversed());
            vo.setEvents(events);
            vo.setEventCnt(events.size());
        }
        // 告警故障
        vo.setIncident(incidentInfo);
        vo.setStartTime(hisAlertPO.getStartTime() == 0L ? hisAlertPO.getCreateAt().getTime() / 1000 : hisAlertPO.getStartTime());

        if (Strings.isNotEmpty(hisAlertPO.getEventMetricInfoJson())) {
            List<N9eAlertRsp.EventMetricInfo> infos = JsonUtils.toList(hisAlertPO.getEventMetricInfoJson(), N9eAlertRsp.EventMetricInfo.class);
            if (org.apache.commons.collections4.CollectionUtils.isNotEmpty(infos)){
                infos.sort(Comparator.comparing(N9eAlertRsp.EventMetricInfo::getMainMetric).reversed());
                vo.setEventMetricInfoJson(infos);
                // 修改tag中的promql
                Optional<N9eAlertRsp.EventMetricInfo> metricInfoOptional = infos.stream().filter(info -> info.getMainMetric().equals(1)).findAny();
                metricInfoOptional.ifPresent(eventMetricInfo -> vo.getLabels().put("prom_ql", eventMetricInfo.getMetricQl()));
            }
        }else{
            String promQl = vo.getLabels().get("prom_ql");
            if (Strings.isNotEmpty(promQl)){
                N9eAlertRsp.EventMetricInfo metricInfo = new N9eAlertRsp.EventMetricInfo();
                metricInfo.setMetricQl(promQl);
                metricInfo.setMetricName("指标数据");
                metricInfo.setDescribe(vo.getTitle());
                vo.setEventMetricInfoJson(Collections.singletonList(metricInfo));
            }
        }
        vo.setEventBeginTime(hisAlertPO.getEventBeginTime());
        return vo;
    }

    public List<HisAlertPO> listBetweenId(Long minId, Long maxId, int size) {
        if (minId == null || maxId == null || minId >= maxId) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<HisAlertPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.gt(HisAlertPO::getId, minId)
                .le(HisAlertPO::getId, maxId)
                .orderByAsc(HisAlertPO::getId)
                .last("LIMIT " + size);
        return this.getBaseMapper().selectList(queryWrapper);
    }

    public Long getMaxIdBeforeDayGap(int dayGap) {
        LocalDateTime thresholdTime = LocalDateTime.now().minusDays(dayGap);
        Long maxId = this.getBaseMapper().selectMaxIdByCreateAtBefore(
                Date.from(thresholdTime.atZone(ZoneId.systemDefault()).toInstant()));
        return maxId != null ? maxId : 0L;
    }

}
