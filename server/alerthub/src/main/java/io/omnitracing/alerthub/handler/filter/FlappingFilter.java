package io.omnitracing.alerthub.handler.filter;

import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.cache.object.FlappingRuleConfig;
import io.omnitracing.alerthub.cache.object.IncidentControlState;
import io.omnitracing.alerthub.dto.operate.AuditFlapping;
import io.omnitracing.alerthub.handler.context.ExchangeContext;
import io.omnitracing.alerthub.util.JsonUtils;
import org.apache.commons.lang3.time.DateFormatUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;

import java.time.Instant;
import java.util.Date;
import java.util.concurrent.TimeUnit;

import static com.google.common.base.Preconditions.checkNotNull;
import static java.lang.Math.toIntExact;

/**
 * 收敛 Filter
 * - 1440 分钟内，相同的故障发生 3 次及以上则进入抖动状态，未来 30 分钟内不再发送新的故障通知
 */
@Order(1)
public class FlappingFilter implements Filter {

    private static final Logger log = LoggerFactory.getLogger(FlappingFilter.class);

    @Override
    public void doFilter(ExchangeContext exchange, FilterChain chain) {
        checkNotNull(exchange.getIncident(), "not found incident");

        final ActiveIncident inc = exchange.getIncident();
        if (inc == null) {
            throw new IllegalStateException("Bad ExchangeContext, incident should not be null in FlappingFilter. alertEvent = "
                    + JsonUtils.toString(exchange.getEvent()));
        }

        FlappingRuleConfig rule = exchange.getCacheManager().getFlappingRule(inc.getGroupId());
        if (rule == null) {
            log.error("Flapping rule not found by group " + inc.getGroupId());
            chain.doFilter(exchange, false);
            return;
        }

        CacheManager cm = exchange.getCacheManager();
        if (isFlapping(inc, cm)) {     // 抖动状态判定成功, 不发送通知
            IncidentControlState state = cm.getIncControlState(inc.getGroupId(), inc.getHash());
            log.info("Flapping incident with hash {}, incident_id = {}, flapping before {}",
                    inc.getHash(), inc.getIncidentId(),
                    DateFormatUtils.format(new Date(TimeUnit.SECONDS.toMillis(state.getFlappingBefore())), "yyyy-MM-dd HH:mm:ss"));
            exchange.getEventBus().publishEvent(AuditFlapping.toFlappingIncidentEvent(inc, rule, state.getFlappingBefore()));
            chain.doFilter(exchange, true);
            return;
        }

        long ts = inc.getLastTime();
//        if (ts <= 0) {
            ts = Instant.now().getEpochSecond();
//        }
        int triggeredTimes = cm.countTriggeredTimesByRange(
                inc.getGroupId(), inc.getHash(), ts - rule.getInMinutes() * 60, ts, toIntExact(rule.getMaxChanges()));

        // 触发次数达到策略阈值
        if (triggeredTimes >= rule.getMaxChanges()) {
            log.info("Trigger flapping with hash {}, incident_id = {}, flapping before {}",
                    inc.getHash(), inc.getIncidentId(),
                    DateFormatUtils.format(new Date(TimeUnit.SECONDS.toMillis(ts + rule.getMuteMinutes() * 60)), "yyyy-MM-dd HH:mm:ss"));
            long flappingBeforeTs = ts + rule.getMuteMinutes() * 60;
            cm.flappingBefore(inc.getGroupId(), inc.getHash(), flappingBeforeTs);
            exchange.getEventBus().publishEvent(AuditFlapping.toFlappingIncidentEvent(inc, rule, flappingBeforeTs));

            chain.doFilter(exchange, true);
            return;
        }

        chain.doFilter(exchange, false);
    }

    private boolean isFlapping(ActiveIncident inc, CacheManager cm) {
        long tt = inc.getLastTime();
//        if (tt <= 0) {
            tt = Instant.now().getEpochSecond();
//        }
        IncidentControlState state = cm.getIncControlState(inc.getGroupId(), inc.getHash());
        if (state == null) {
            return false;
        }
        return state.getFlappingBefore() >= tt;
    }

}
