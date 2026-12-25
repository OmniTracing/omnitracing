package io.omnitracing.alerthub.handler.filter;

import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.cache.object.SilenceRuleConfig;
import io.omnitracing.alerthub.dto.operate.AuditSilence;
import io.omnitracing.alerthub.handler.context.ExchangeContext;
import io.omnitracing.alerthub.util.JsonUtils;
import org.apache.commons.collections4.CollectionUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static com.google.common.base.Preconditions.checkNotNull;
import static org.springframework.util.CollectionUtils.isEmpty;

/**
 * 告警静默
 */
@Order(4)
public class SilenceFilter implements Filter {

    private static final Logger log = LoggerFactory.getLogger(SilenceFilter.class);

    @Override
    public void doFilter(ExchangeContext exchange, FilterChain chain) {
        checkNotNull(exchange.getIncident());
        final ActiveIncident inc = exchange.getIncident();
        final long groupId = inc.getGroupId();

        List<SilenceRuleConfig> rules = exchange.getCacheManager().getSilenceRule(groupId);
        if (isEmpty(rules)) {
            chain.doFilter(exchange, false);
            return;
        }

        AtomicReference<SilenceRuleConfig> ruleRef = new AtomicReference<>();
        boolean silence = rules.stream()
                .filter(r -> r.isEffective(inc.getStartTime()))
                .anyMatch(r -> {
                    if (CollectionUtils.isEmpty(r.getFilters())) {
                        return false;
                    }
                    boolean match = r.getFilters().stream().anyMatch(inc::matches);
                    if (match) {
                        ruleRef.set(r);
                    }
                    return match;
                });

        if (silence) {
            // 静默处理, 不发送通知
            log.info("Incident({}) has been silenced by rule {}, title = {}",
                    inc.getIncidentId(), JsonUtils.toString(ruleRef.get()), inc.getTitle());

            // i_m_silence 事件
            exchange.getEventBus().publishEvent(
                    AuditSilence.toSilenceEvent(inc.getIncidentId(), ruleRef.get().getId(), ruleRef.get().getRuleName()));
            chain.doFilter(exchange, true);
            return;
        }

        chain.doFilter(exchange, false);

    }

}
