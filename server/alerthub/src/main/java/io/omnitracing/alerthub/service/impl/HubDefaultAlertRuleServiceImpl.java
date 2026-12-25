package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.dto.n9e.AlertRuleAddReq;
import io.omnitracing.alerthub.dto.n9e.AlertRuleAddRsp;
import io.omnitracing.alerthub.dto.n9e.AlertRuleResponse;
import io.omnitracing.alerthub.dto.n9e.N9eResponse;
import io.omnitracing.alerthub.dto.n9e.QueriesItem;
import io.omnitracing.alerthub.dto.n9e.RuleConfig;
import io.omnitracing.alerthub.repository.domain.HubDefaultAlertRule;
import io.omnitracing.alerthub.repository.mapper.HubDefaultAlertRuleMapper;
import io.omnitracing.alerthub.service.HubDefaultAlertRuleService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.util.http.HttpFluentUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
public class HubDefaultAlertRuleServiceImpl extends ServiceImpl<HubDefaultAlertRuleMapper, HubDefaultAlertRule> implements HubDefaultAlertRuleService {

    /**
     * 默认组ID
     */
    /**
     * 查询 n9e 规则列表
     *
     * <p>默认值原为 {@code http://%s/v1/n9e/alert-rule/list}：{@code %s} 由 Polaris 按
     * modid/cmdid 解析后填入。本仓不再依赖 Polaris，服务发现走集群 DNS，因此默认值改为
     * 可直接使用的 URL。若部署时 n9e 服务名不同，通过配置覆盖即可。
     */
    @Value("${alert.n9e.queryAlertRuleUrl:http://ui-console:8000/v1/n9e/alert-rule/list}")
    private String queryAlertRuleUrl;

    /**
     * 新增规则
     *
     * <p>同 {@link #queryAlertRuleUrl}：去掉了 Polaris 占位符。
     */
    @Value("${alert.n9e.addAlertRuleUrl:http://ui-console:8000/v1/n9e/alert-rules}")
    private String addAlertRuleUrl;

    /**
     * 授权码
     */
    @Value("${alert.n9e.auth:}")
    private String addAlertAuth;

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    /**
     * 占位符
     */
    private final static String Placeholder = "replace_your_service_name";

    /**
     * 默认告警的规则的备注信息，默认会拿着个备注的
     */
    private final static String DEFAULT_NOTE = "默认兜底告警";

    /**
     * 兜底告警默认tags
     */
    private final static String DEFAULT_TAGS = "defaultRule=true";

    /**
     * 这里会复制夜莺的告警规则，条件为：默认业务组的附加标签为“defaultRule=true”的告警规则
     *
     * @param serviceName
     * @return
     */
    @Override
    public List<HubDefaultAlertRule> add(String serviceName) {
        // 查不到管理组ID，使用默认组
        Long groupId = apolloApplicationConfig.getDefaultGroupId();
        try {
            // 查询规则模板
            String result = HttpFluentUtil.get(queryAlertRuleUrl)
                    .addParameter("groupId", String.valueOf(apolloApplicationConfig.getDefaultGroupId()))
//                    .addParameter("note", DEFAULT_NOTE)
                    .addHeader("Authorization", addAlertAuth)
                    .asString();
            log.info("query alert rule serviceName={}, result={}", serviceName, result);
            N9eResponse<List<AlertRuleResponse>> response = JsonUtils.toObject(result, new TypeReference<N9eResponse<List<AlertRuleResponse>>>() {
            });
            List<AlertRuleAddReq> reqList = new ArrayList<>();
            List<AlertRuleResponse> responseDat = response.getDat();
            if (CollectionUtils.isEmpty(responseDat)) {
                log.info("alert rule is null, m_templateRuleIdList={}", serviceName);
                return null;
            }
            // 过滤tag
            responseDat = responseDat.stream().filter(o -> CollectionUtils.isNotEmpty(o.getAppendTags()) && o.getAppendTags().contains(DEFAULT_TAGS))
                    .collect(Collectors.toList());
            // 查询服务信息
            List<HubDefaultAlertRule> hubDefaultAlertRules = listByServiceName(serviceName);
            List<Integer> templateRuleIdList = responseDat.stream().map(AlertRuleResponse::getId).distinct().collect(Collectors.toList());
            // 去掉已经添加了的
            if (CollectionUtils.isNotEmpty(hubDefaultAlertRules)) {
                Set<Integer> set = hubDefaultAlertRules.stream().map(HubDefaultAlertRule::getTemplateRuleId).collect(Collectors.toSet());
                templateRuleIdList = templateRuleIdList.stream().filter(o -> !set.contains(o)).collect(Collectors.toList());
            }
            if (CollectionUtils.isEmpty(templateRuleIdList)) {
                log.info("has been add");
                return null;
            }
            for (AlertRuleResponse datItem : responseDat) {
                // 规则名替换
                RuleConfig ruleConfig = datItem.getRuleConfig();
                if (ruleConfig != null) {
                    List<QueriesItem> queries = ruleConfig.getQueries();
                    if (CollectionUtils.isNotEmpty(queries)) {
                        for (QueriesItem query : queries) {
                            String ql = query.getPromQl();
                            if (StringUtils.isNotBlank(ql)) {
                                // 将占位符替换成服务名
                                query.setPromQl(ql.replaceAll(Placeholder, serviceName));
                            }

                        }
                    }
                }
                AlertRuleAddReq req = new AlertRuleAddReq();
                BeanUtils.copyProperties(datItem, req);
                // groupId替换
                req.setGroupId(groupId);
                // 默认开启
                req.setDisabled(0);
                // 规则名
                req.setName(serviceName + " | " + req.getName());
                List<String> appendTags = req.getAppendTags();
                if (CollectionUtils.isNotEmpty(appendTags)) {
                    appendTags.remove(DEFAULT_TAGS);
                }
                reqList.add(req);
            }
            // 保存规则
            String addResult = HttpFluentUtil.post(addAlertRuleUrl)
                    .addHeader("Authorization", addAlertAuth)
                    .bodyJson(JsonUtils.toString(reqList))
                    .asString();
            log.info("add alert rule serviceName={}, addResult={}", serviceName, addResult);
            N9eResponse<AlertRuleAddRsp> addResponse = JsonUtils.toObject(addResult, new TypeReference<N9eResponse<AlertRuleAddRsp>>() {
            });
            AssertUtils.isTrue(addResponse != null && StringUtils.isBlank(addResponse.getErr()), "新增规则失败");
            AssertUtils.isTrue(addResponse.getDat() != null && StringUtils.isNotBlank(addResponse.getDat().getId()), "新增规则失败");
            String[] ruleIdList = addResponse.getDat().getId().split(",");

            List<HubDefaultAlertRule> insertList = new ArrayList<>();
            for (int i = 0; i < responseDat.size(); i++) {
                AlertRuleResponse alertRule = responseDat.get(i);
                insertList.add(new HubDefaultAlertRule()
                        .setTemplateRuleId(alertRule.getId())
                        .setRuleId(Integer.parseInt(ruleIdList[i]))
                        .setRuleName(alertRule.getName())
                        .setServiceName(serviceName));
            }
            // 保存
            this.saveBatch(insertList);
            return insertList;
        } catch (IOException e) {
            log.error("result", e);
        }
        return null;
    }

    @Override
    public HubDefaultAlertRule get(String serviceName, Integer ruleId) {
        if (StringUtils.isBlank(serviceName)) {
            return null;
        }
        return this.getOne(new LambdaQueryWrapper<HubDefaultAlertRule>()
                        .eq(HubDefaultAlertRule::getRuleId, ruleId)
                        .eq(HubDefaultAlertRule::getServiceName, serviceName)
                , false);
    }

    /**
     * 通过默认规则ID查询
     *
     * @param serviceName
     * @return
     */
    private List<HubDefaultAlertRule> listByServiceName(String serviceName) {
        if (StringUtils.isBlank(serviceName)) {
            return null;
        }
        return this.list(new LambdaQueryWrapper<HubDefaultAlertRule>()
                .eq(HubDefaultAlertRule::getServiceName, serviceName)
        );
    }

}




