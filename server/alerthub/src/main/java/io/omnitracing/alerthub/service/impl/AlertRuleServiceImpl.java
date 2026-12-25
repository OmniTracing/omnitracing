package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import io.omnitracing.alerthub.repository.domain.AlertRulePO;
import io.omnitracing.alerthub.repository.mapper.AlertRuleMapper;
import io.omnitracing.alerthub.service.AlertRuleService;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * alert_rule表对应的Service实现
 * 注意：该表使用bigint类型的秒级时间戳（create_at/update_at）作为时间字段
 */
@Service
public class AlertRuleServiceImpl extends ServiceImpl<AlertRuleMapper, AlertRulePO> implements AlertRuleService {

    /**
     * 缓存10s过期后自动重新加载
     */
    private final LoadingCache<Long, AlertRulePO> alertRuleCache = Caffeine.newBuilder()
            .maximumSize(10000L)
            .expireAfterWrite(10, TimeUnit.SECONDS)
            .build(this::queryRuleFromDb);

    @Override
    public AlertRulePO queryById(Long id) {
        if (id == null || id <= 0) {
            return null;
        }
        return alertRuleCache.get(id);
    }

    private AlertRulePO queryRuleFromDb(Long id) {
        return this.getById(id);
    }


}
