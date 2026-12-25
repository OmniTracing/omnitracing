package io.omnitracing.alerthub.handler.filter;

import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.async.event.AlertMergeToIncidentEvent;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.cache.object.GroupRuleConfig;
import io.omnitracing.alerthub.dto.operate.AuditStorm;
import io.omnitracing.alerthub.handler.HandleException;
import io.omnitracing.alerthub.handler.context.ExchangeContext;
import io.omnitracing.alerthub.util.JsonUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.omnitracing.alerthub.util.ValueExtractor.extractValues;
import static java.util.stream.Collectors.groupingBy;
import static org.springframework.util.CollectionUtils.isEmpty;

/**
 * 告警聚合策略处理
 */
@Order(0)
public class GroupFilter implements Filter {

    private static final Logger log = LoggerFactory.getLogger(GroupFilter.class);

    @Override
    public void doFilter(ExchangeContext exchange, FilterChain chain) {
        final AlertEvent event = exchange.getEvent();
        final String title = event.getTitle();
        final long groupId = event.getGroupId();

        // 读取告警聚合策略
        GroupRuleConfig rule = exchange.getCacheManager().getGroupRule(groupId);
        if (rule == null) {
            log.info("[{}] Group rule not found for groupId = {}, use default", title, groupId);
            rule = GroupRuleConfig.DEFAULT;
        }

        boolean merged = true;
        ActiveIncident ref = null;

        // Default - 不聚合模式: 不进行聚合，每一个告警都会生成一个新故障。
        if ("n".equals(rule.getMode())) {
            ref = event.generateIncident(rule.getMode());
            merged = false;
        }
        // 规则聚合模式: 当告警的部分属性或标签与某个未关闭故障完全相同时，将告警合入故障。
        else if ("r".equals(rule.getMode())) {
            // 根据 hash 值尝试判断一次是否存在相同 hash 的活跃故障, PS: 日志告警场景需要
            String lastId = exchange.getCacheManager().lastIncidentIdOfHash(groupId, event.getHash());
            if (lastId != null) {
                ActiveIncident lastIncInfo = exchange.getCacheManager().getIncidentCacheInfo(groupId, lastId);
                if (lastIncInfo != null && lastIncInfo.getCloseTime() <= 0
                        && isInMergeWindow(event, lastIncInfo, rule)) {
                    ref = lastIncInfo;
                    log.info("[{}] Matched active incident by hash: {}, alertEvent: {}, ref incident: {}",
                            title, event.getHash(), event, ref);
                }
            }

            if (ref == null) {
                // hash 匹配失败, 走规则匹配
                List<String[]> conditions = rule.getEquals();
                for (String[] matchKeys : conditions) {
                    Map<String, List<String>> matchKeyGroup = Arrays.stream(matchKeys)
                            .collect(groupingBy(s -> s.startsWith("labels.") ? "labels" : "attrs"));

                    Map<String, String> attrEqs = extractValues(event, matchKeyGroup.get("attrs"));
                    Map<String, String> labelEqs = extractValues(event, matchKeyGroup.get("labels"));

                    // 前置校验当前 event 是否包含所有匹配的labels 且值不为空, 否则直接跳过
                    if (!isEmpty(matchKeyGroup.get("labels"))
                            && labelEqs.size() != matchKeyGroup.get("labels").size()) {
                        continue;
                    }

                    // match active incident
                    List<ActiveIncident> actives = exchange.getLabelSelector().doSelect(groupId, attrEqs, labelEqs, 5);
                    log.info("[{}] Matches {} active incidents by condition: {}", title, actives.size(), Arrays.toString(matchKeys));
                    if (!actives.isEmpty()) {
                        ref = actives.stream().max(
                                (i1, i2) -> (int) (i1.getLastTime() - i2.getLastTime())).get();
                        log.info("[{}] Matched active incident: {} with rule {}, alertEvent: {}",
                                title, ref, JsonUtils.toString(rule), event);
                        break;
                    }
                }
            }

            // Not Match, 合并至新的故障
            if (ref == null) {
                ref = event.generateIncident(rule.getMode());
                merged = false;
                log.info("[{}] Matches active incidents failed by rule {}, alertEvent: {}, Gen new incident: {}",
                        title, JsonUtils.toString(rule), JsonUtils.toString(event), ref);
            } else {
                // 聚合窗口判断
                if (rule.getTimeWindow() > 0) {
                    merged = isInMergeWindow(event, ref, rule);
                    if (!merged) {
                        log.info("[{}] Merge failed by time window, alert time: {}, first alert time: {}, last time: {}, " +
                                        "alertEvent: {}, ref incident: {}, Gen new incident",
                                title, event.getStartTime(), ref.getStartTime(), ref.getLastTime(), event, ref);
                        ref = event.generateIncident(rule.getMode());
                    }
                }

	            // 风暴预警, 仅预警一次 (聚合达到多少条后, 发送提醒: 告警内容 + 告警次数 + 告警时间窗口)
//                int alertCnt = exchange.getCacheManager().countTriggeringAlerts(ref.getIncidentId());

                final String iid = ref.getIncidentId();
                if (rule.getStormThreshold() > 0
                        && ref.getAlertCnt() == (rule.getStormThreshold() - 1)) {
                    Set<String> alertHashes = exchange.getCacheManager().listHashesOfIncident(iid);
                    if (ref.getAlertCnt() != alertHashes.size()) {
                        log.warn("Alert count not match, incidentId: {}, alertCnt: {}, alertHashes: {}",
                                iid, ref.getAlertCnt(), alertHashes.size());
                    }
                    if (!alertHashes.contains(event.getHash())) {
                        // 新告警合并
                        log.info("[{}] Send alarm storm notification", title);
                        exchange.getEventBus().publishEvent(AuditStorm.toStormAlarm(ref, rule.getStormThreshold()));
                    }

                }
            }
        } else {
            log.error("Unknown group mode: {}", rule.getMode());
        }

        try {
            if (ref != null) {
                exchange.setIncident(ref);
                // 当前触发事件: 告警-合并至故障, 传播事件: 新故障-触发 (当合并入的故障是新产生的时)
                exchange.getEventBus().publishEvent(AlertMergeToIncidentEvent.toIncidentEvent(event, ref));
            }

            chain.doFilter(exchange, merged);

        } catch (Exception e) {
            throw new HandleException(e);
        }
    }

    private boolean isInMergeWindow(AlertEvent event, ActiveIncident target, GroupRuleConfig rule) {
        if (event == null || target == null || rule == null) {
            return false;
        }
        if ("r".equals(rule.getMode()) && rule.getTimeWindow() > 0) {
            long lastTime = target.getLastTime(), firstAlertTime = target.getStartTime();
            long alertTime = event.getStartTime();

            final long timeWindow = Duration.ofMinutes(rule.getTimeWindow()).getSeconds();
            final long daySeconds = 86400;

            return (alertTime - lastTime) < timeWindow && (firstAlertTime > 0 && alertTime - firstAlertTime < daySeconds);
        }
        return false;
    }



}
