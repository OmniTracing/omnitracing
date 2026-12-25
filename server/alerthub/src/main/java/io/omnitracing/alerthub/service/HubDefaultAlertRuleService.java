package io.omnitracing.alerthub.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.alerthub.repository.domain.HubDefaultAlertRule;

import java.util.List;

/**
* @description 针对表【hub_default_alert_rule(默认告警生成记录表)】的数据库操作Service
* @createDate 2024-07-03 17:15:25
*/
public interface HubDefaultAlertRuleService extends IService<HubDefaultAlertRule> {

    /**
     * 批量新增规则
     * @param serviceName
     * @return
     */
    List<HubDefaultAlertRule> add(String serviceName);

    /**
     * 查询默认规则
     * @param serviceName
     * @param ruleId
     * @return
     */
    HubDefaultAlertRule get(String serviceName, Integer ruleId);
}
