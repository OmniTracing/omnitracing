package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.cache.object.ActiveIncident;

import java.util.List;

/**
 * @create 2024/2/20 20:08
 * @description 告警分派逻辑
 */
public interface HubAlertSmartDispatchRelationService {


    /**
     * 智能分派，查询对应的负责人
     *
     * @param activeIncident
     * @return
     */
    List<Long> querySmartDispatchUserIds(ActiveIncident activeIncident);


    /**
     * 智能分派，查询具体模版
     *
     * @param activeIncident
     * @return
     */
    Long querySmartDispatchTemplateId(ActiveIncident activeIncident);
}
