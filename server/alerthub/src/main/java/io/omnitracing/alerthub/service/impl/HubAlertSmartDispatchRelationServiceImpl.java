package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.omnitracing.alerthub.util.transform.DataTransformer;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.common.bo.req.SmartMatchReqBO;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.enums.ResourceTypeEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.repository.domain.HubAlertDispatchRelationPO;
import io.omnitracing.alerthub.repository.domain.SubscribeResourcePO;
import io.omnitracing.alerthub.repository.mapper.HubAlertDispatchRelationMapper;
import io.omnitracing.alerthub.service.*;
import io.omnitracing.alerthub.web.controller.resp.SubscribeResourceReqVO;
import io.omnitracing.alerthub.web.controller.resp.SubscribeResourceRespVO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
    private AlertTemplateService alertTemplateService;
    @Autowired
    private UserService userService;
    @Autowired
    private UserGroupMemberService userGroupMemberService;
    @Autowired
    private BusiGroupMemberService busiGroupMemberService;
    @Autowired
    private SubscribeResourceService subscribeResourceService;
    @Autowired
    private HubAlertDispatchRelationMapper hubAlertDispatchRelationMapper;

    @Override
    public List<Long> querySmartDispatchUserIds(ActiveIncident activeIncident) {
        try {
            String incidentType = replaceSpecialChar(String.valueOf(DataTransformer.evaluate(JSON.toJSONString(activeIncident), apolloApplicationConfig.getIncidentTypeRule(), new HashMap<>())));
            log.info("智能分派匹配故障类型:{}", incidentType);
            SmartMatchReqBO queryObj = new SmartMatchReqBO();
            String serviceName = replaceSpecialChar(String.valueOf(DataTransformer.evaluate(JSON.toJSONString(activeIncident), apolloApplicationConfig.getServiceNameRule(), new HashMap<>())));
            if (AlertDispatcherConstants.DUBBO_API.equals(incidentType)) {
                queryObj.setDubboApi(replaceSpecialChar(String.valueOf(DataTransformer.evaluate(JSON.toJSONString(activeIncident), apolloApplicationConfig.getApiRule(), new HashMap<>()))));
            } else if (AlertDispatcherConstants.HTTP_API.equals(incidentType)) {
                queryObj.setHttpUrl(serviceName + "#" + replaceSpecialChar(String.valueOf(DataTransformer.evaluate(JSON.toJSONString(activeIncident), apolloApplicationConfig.getApiRule(), new HashMap<>()))));
            }
            queryObj.setServiceName(serviceName);
            //走新的资源订阅表
            List<SubscribeResourcePO> matchSubscribeResource = subscribeResourceService.smartMatch(queryObj);
            log.info("命中资源订阅内容:{}", JSON.toJSONString(matchSubscribeResource));
            List<Long> userIdList = matchSubscribeResource.stream().map(SubscribeResourcePO::getUserId).collect(Collectors.toList());
            if (CollectionUtils.isEmpty(userIdList)) {
                //全部匹配不上，通知故障所在组的所有人
                List<Long> busiUserIdList = busiGroupMemberService.queryByBizGroupId(activeIncident.getGroupId());
                userIdList.addAll(busiUserIdList);
            }
            return userIdList;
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
