package io.omnitracing.alerthub.handler.filter;

import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.cache.object.InhibitRuleConfig;
import io.omnitracing.alerthub.dto.operate.AuditInhibit;
import io.omnitracing.alerthub.handler.context.ExchangeContext;
import io.omnitracing.alerthub.handler.selector.LabelSelector;
import io.omnitracing.alerthub.util.JsonUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static com.google.common.base.Preconditions.checkNotNull;
import static io.omnitracing.alerthub.util.ValueExtractor.extractValues;
import static io.omnitracing.alerthub.util.ValueExtractor.strictMatch;
import static java.util.Arrays.asList;
import static java.util.stream.Collectors.toList;
import static org.springframework.util.CollectionUtils.isEmpty;

/**
 * 告警抑制策略处理
 * - 当新触发故障满足 targets 条件 && 活跃故障满足 sources 条件 && 新触发故障与活跃故障 equals 维度相同, 则抑制当前触发故障
 */
@Order(5)
public class InhibitFilter implements Filter {

    private static final Logger log = LoggerFactory.getLogger(InhibitFilter.class);

    @Override
    public void doFilter(ExchangeContext exchange, FilterChain chain) {
        checkNotNull(exchange.getIncident());
        final long groupId = exchange.getIncident().getGroupId();
        String id = exchange.getIncident().getIncidentId();

        List<InhibitRuleConfig> rules = exchange.getCacheManager().getInhibitRules(groupId);
        if (isEmpty(rules)) {
            log.info("{} - Inhibit rule not found for groupId = {}", id, groupId);
            chain.doFilter(exchange, false);
            return;
        }

        // 排除禁用规则
        rules = rules.stream().filter(r -> r.getStatus() > 0).collect(toList());

        final ActiveIncident inc = exchange.getIncident();
        final LabelSelector labelSelector = exchange.getLabelSelector();

        AtomicReference<InhibitRuleConfig> rr = new AtomicReference<>();
        AtomicReference<ActiveIncident> sourceInc = new AtomicReference<>();
        boolean inhibit = rules.stream().anyMatch(r -> {
            if (isEmpty(r.getTargetFilters()) || isEmpty(r.getSourceFilters())) {
                return false;
            }
            log.debug("{} - match by rule {}", id, JsonUtils.toString(r));

            // 当前触发故障模式匹配
            boolean matches = r.getTargetFilters().stream().anyMatch(inc::matches);
            log.debug("{} - targets matches = {}", id, matches);

            if (matches && r.getEquals() != null && r.getEquals().length > 0) {
                rr.set(r);
                final Map<String, String> leftMap = extractValues(inc, asList(r.getEquals()));
                if ( !strictMatch(leftMap, r.getEquals())) {
                    return false;
                }

                List<ActiveIncident> actives = labelSelector.doSelect(groupId, r.getSourceFilters());
                Optional<ActiveIncident> opt = actives.stream().parallel()
                        .filter(ai -> leftMap.equals(extractValues(ai, asList(r.getEquals()))))
                        .findAny();
                opt.ifPresent(sourceInc::set);

                return opt.isPresent();
            }
            return false;
        });

        if (inhibit) {
            log.info("Incident({}) has been inhibit by rule {}, title = {}",
                    inc.getIncidentId(), JsonUtils.toString(rr.get()), inc.getTitle());
            // i_m_inhibit(抑制屏蔽) 事件
            exchange.getEventBus().publishEvent(AuditInhibit.toInhibitEvent(inc, rr.get(), sourceInc.get()));
            chain.doFilter(exchange, true);
            return;
        }

        chain.doFilter(exchange, false);
    }


}
