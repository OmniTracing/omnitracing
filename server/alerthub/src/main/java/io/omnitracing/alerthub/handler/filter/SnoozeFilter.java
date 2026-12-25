package io.omnitracing.alerthub.handler.filter;

import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.handler.context.ExchangeContext;
import org.apache.commons.lang3.time.DateFormatUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;

import java.time.Instant;
import java.util.Date;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * 告警屏蔽处理器
 */
@Order(2)
public class SnoozeFilter implements Filter {

    private static final Logger log = LoggerFactory.getLogger(SnoozeFilter.class);

    @Override
    public void doFilter(ExchangeContext exchange, FilterChain chain) {
        checkNotNull(exchange.getIncident(), "not found incident");
        final ActiveIncident inc = exchange.getIncident();

        long snoozeBefore = inc.getSnoozedBefore();
        if (snoozeBefore > 0) {
            if (Instant.now().getEpochSecond() < snoozeBefore) {
                log.info("Snooze incident with id {},  hash {}, snooze finish time {}",
                        inc.getIncidentId(), inc.getHash(),
                        DateFormatUtils.format(new Date(snoozeBefore * 1000), "yyyy-MM-dd HH:mm:ss"));
                chain.doFilter(exchange, true);
                return;
            }
        }

        // TODO 通过告警指纹提取静默规则
        chain.doFilter(exchange, false);
    }

}
