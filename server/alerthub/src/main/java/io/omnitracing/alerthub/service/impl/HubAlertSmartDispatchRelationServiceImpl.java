package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.util.transform.DataTransformer;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.BusiGroupMemberService;
import io.omnitracing.alerthub.service.HubAlertSmartDispatchRelationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @create 2024/2/20 20:10
 * @description
 */
@Service
@Slf4j
public class HubAlertSmartDispatchRelationServiceImpl implements HubAlertSmartDispatchRelationService {

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private BusiGroupMemberService busiGroupMemberService;

    @Override
    public List<Long> querySmartDispatchUserIds(ActiveIncident activeIncident) {
        try {
            return busiGroupMemberService.queryByBizGroupId(activeIncident.getGroupId());
        } catch (Exception e) {
            log.error("智能分派人检索异常:", e);
        }
        return null;
    }

    @Override
    public Long querySmartDispatchTemplateId(ActiveIncident activeIncident) {
        try {
            String incidentType = replaceSpecialChar(String.valueOf(DataTransformer.evaluate(JSON.toJSONString(activeIncident), apolloApplicationConfig.getIncidentTypeRule(), new HashMap<>())));
            log.info("智能分派匹配故障类型:{}", incidentType);
            Map<String, Integer> templateRule = JSON.parseObject(apolloApplicationConfig.getIncidentTemplateRule(), Map.class);
            return Long.valueOf(templateRule.get(incidentType));
        } catch (Exception e) {
            log.error("智能分派模版检索异常:", e);
        }
        return null;
    }

    private String replaceSpecialChar(String input) {
        return input.replaceAll("\n", "").replaceAll(" ", "");
    }
}
