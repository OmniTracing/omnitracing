package io.omnitracing.alerthub.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.alerthub.repository.domain.AlertRulePO;

import java.util.Collection;
import java.util.List;

/**
 * alert_rule表对应的Service接口，该表由n9e项目维护
 */
public interface AlertRuleService extends IService<AlertRulePO> {

    /**
     * 根据规则ID查询告警规则（带Caffeine本地缓存）
     * 该表由n9e项目维护，规则可能在n9e侧被修改，缓存过期后自动重新加载
     */
    AlertRulePO queryById(Long id);

}
