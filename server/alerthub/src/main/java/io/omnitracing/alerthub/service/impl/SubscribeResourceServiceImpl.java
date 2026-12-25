package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.google.common.collect.Lists;
import com.google.common.eventbus.Subscribe;
import io.omnitracing.alerthub.cache.CacheKey;
import io.omnitracing.alerthub.common.bo.req.PrometheusReqBO;
import io.omnitracing.alerthub.common.bo.req.SmartMatchReqBO;
import io.omnitracing.alerthub.common.bo.resp.APMIndexRespBO;
import io.omnitracing.alerthub.common.bo.resp.SubscribeResourceRespBO;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.enums.ResourceTypeEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.model.BasePageResponse;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.repository.domain.AlertStrategyConfigPO;
import io.omnitracing.alerthub.repository.domain.SubscribeResourcePO;
import io.omnitracing.alerthub.repository.mapper.SubscribeResourceMapper;
import io.omnitracing.alerthub.service.*;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.LocalPageUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.resp.SubscribeResourceReqVO;
import io.omnitracing.alerthub.web.controller.resp.SubscribeResourceRespVO;
import io.omnitracing.alerthub.util.BeanConvertUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.redisson.RedissonList;
import org.redisson.api.RKeys;
import org.redisson.api.RList;
import org.redisson.api.RedissonClient;
import org.redisson.codec.JsonJacksonCodec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static io.omnitracing.alerthub.cache.CacheKey.*;
import static io.omnitracing.alerthub.exception.ValidationErrorCode.PARAM_ERROR;

/**
 * @create 2024/4/9 11:10
 * @description 资源订阅service
 */
@Service
@Slf4j
public class SubscribeResourceServiceImpl extends ServiceImpl<SubscribeResourceMapper, SubscribeResourcePO> implements SubscribeResourceService {

    @Autowired
    private UserService userService;
    @Autowired
    private PrometheusService prometheusService;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private RedissonClient redisson;
    @Autowired
    private ApmIndexService apmIndexService;

    @Override
    public BasePageResponse<SubscribeResourceRespVO> list(SubscribeResourceReqVO subscribeResourceReqVO) {
        ResourceTypeEnum matchResourceType = ResourceTypeEnum.of(subscribeResourceReqVO.getResourceType());
        AssertUtils.isNotNull(matchResourceType, PARAM_ERROR.getMessage());
        //查询可以订阅的资源信息
        BasePageData<SubscribeResourceRespBO> resourceRespBOBasePageData = new BasePageData<>();
        if (ResourceTypeEnum.DUBBO_API.equals(matchResourceType)) {
            resourceRespBOBasePageData = this.queryResourceFromCache(subscribeResourceReqVO);
        } else if (ResourceTypeEnum.HTTP_URL.equals(matchResourceType)) {
            resourceRespBOBasePageData = this.queryResourceFromCache(subscribeResourceReqVO);
        } else if (ResourceTypeEnum.SERVICE_NAME.equals(matchResourceType)) {
            resourceRespBOBasePageData = this.queryAllServiceName(subscribeResourceReqVO);
        }
        if (CollectionUtils.isEmpty(resourceRespBOBasePageData.getItems())) {
            return new BasePageResponse<>(BasePageData.emptyPage());
        }
        List<SubscribeResourceRespBO> subscribeResourceRespBOList = resourceRespBOBasePageData.getItems();
        List<String> resourceNameList = subscribeResourceRespBOList.stream().map(SubscribeResourceRespBO::getResourceName).collect(Collectors.toList());
        List<SubscribeResourcePO> mySubscribeList = this.batchQuery(resourceNameList, subscribeResourceReqVO.getResourceType(), UserUtil.getUserId());
        List<String> mySubscribeResourceList = mySubscribeList.stream().map(SubscribeResourcePO::getResourceName).collect(Collectors.toList());
        List<SubscribeResourceRespVO> subscribeResourceRespVOList = new ArrayList<>();
        for (SubscribeResourceRespBO subscribeResourceRespBO : subscribeResourceRespBOList) {
            SubscribeResourceRespVO subscribeResourceRespVO = BeanConvertUtils.convert(subscribeResourceRespBO, SubscribeResourceRespVO.class);
            subscribeResourceRespVO.setHasSubscribe(mySubscribeResourceList.contains(subscribeResourceRespVO.getResourceName()));
            subscribeResourceRespVOList.add(subscribeResourceRespVO);
        }
        return new BasePageResponse<>(new BasePageData<>(resourceRespBOBasePageData.isHasNextPage(), subscribeResourceRespVOList, resourceRespBOBasePageData.getTotal()));

    }

    @Override
    public BasePageResponse<SubscribeResourceRespVO> queryMySubscribe(SubscribeResourceReqVO subscribeResourceReqVO) {
        AssertUtils.isTrue(subscribeResourceReqVO.getPageNo() > 0 && subscribeResourceReqVO.getPageSize() > 0, PARAM_ERROR.getMessage());
        //查看自己订阅的资源信息
        LambdaQueryWrapper<SubscribeResourcePO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SubscribeResourcePO::getUserId, subscribeResourceReqVO.getUserId());
        queryWrapper.eq(StringUtils.isNotBlank(subscribeResourceReqVO.getResourceType()), SubscribeResourcePO::getResourceType, subscribeResourceReqVO.getResourceType());
        queryWrapper.eq(StringUtils.isNotBlank(subscribeResourceReqVO.getResourceName()), SubscribeResourcePO::getResourceName, subscribeResourceReqVO.getResourceName());
        queryWrapper.orderByDesc(SubscribeResourcePO::getId);
        Page<SubscribeResourcePO> subscribeResourcePOPage = this.getBaseMapper().selectPage(new Page<>(subscribeResourceReqVO.getPageNo(), subscribeResourceReqVO.getPageSize()), queryWrapper);
        return new BasePageResponse(new BasePageData(subscribeResourcePOPage.hasNext(), BeanConvertUtils.convertList(subscribeResourcePOPage.getRecords(), SubscribeResourceRespVO.class), subscribeResourcePOPage.getTotal()));
    }

    @Override
    public BaseResponse<Boolean> subscribe(SubscribeResourceReqVO subscribeResourceReqVO) {
        LambdaQueryWrapper<SubscribeResourcePO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SubscribeResourcePO::getResourceType, subscribeResourceReqVO.getResourceType());
        queryWrapper.eq(SubscribeResourcePO::getResourceName, subscribeResourceReqVO.getResourceName());
        queryWrapper.eq(SubscribeResourcePO::getUserId, subscribeResourceReqVO.getUserId());
        int currentCount = this.getBaseMapper().selectCount(queryWrapper);
        //前端提示
        AssertUtils.isTrue(currentCount == 0, "该资源已订阅过");
        String resourceName = subscribeResourceReqVO.getResourceName();
        String resourceType = subscribeResourceReqVO.getResourceType();
        ResourceTypeEnum matchResourceType = ResourceTypeEnum.of(resourceType);
        AssertUtils.isTrue(subscribeResourceReqVO.getResourceType() != null && matchResourceType != null, PARAM_ERROR.getMessage());
        AssertUtils.isNotNull(resourceType, PARAM_ERROR.getMessage());
        SubscribeResourcePO subscribeResourcePO = new SubscribeResourcePO();
        subscribeResourcePO.setResourceName(resourceName);
        subscribeResourcePO.setResourceType(resourceType);
        subscribeResourcePO.setUserId(subscribeResourceReqVO.getUserId());
        //因为用了逻辑删除，所以不能用唯一索引保证唯一
        return BaseResponse.build(this.save(subscribeResourcePO));
    }

    @Override
    public List<SubscribeResourcePO> smartMatch(SmartMatchReqBO smartMatchReqBO) {
        String serviceName = smartMatchReqBO.getServiceName();
        String httpUrl = smartMatchReqBO.getHttpUrl();
        String dubboApi = smartMatchReqBO.getDubboApi();
        LambdaQueryWrapper<SubscribeResourcePO> queryWrapper = new LambdaQueryWrapper<>();
        boolean hasCondition = false;
        if (StringUtils.isNotBlank(serviceName)) {
            hasCondition =true;
            queryWrapper.or(wrapper -> wrapper.eq(SubscribeResourcePO::getResourceType, ResourceTypeEnum.SERVICE_NAME).eq(SubscribeResourcePO::getResourceName, serviceName));
        }
        if (StringUtils.isNotBlank(httpUrl)) {
            hasCondition =true;
            queryWrapper.or(wrapper -> wrapper.eq(SubscribeResourcePO::getResourceType, ResourceTypeEnum.HTTP_URL).eq(SubscribeResourcePO::getResourceName, httpUrl));
        }
        if (StringUtils.isNotBlank(dubboApi)) {
            hasCondition =true;
            queryWrapper.or(wrapper -> wrapper.eq(SubscribeResourcePO::getResourceType, ResourceTypeEnum.DUBBO_API).eq(SubscribeResourcePO::getResourceName, dubboApi));
        }
        //避免扫描全部订阅规则
        if(!hasCondition) {
            return Collections.emptyList();
        }
        return this.getBaseMapper().selectList(queryWrapper);
    }

    @Override
    public BaseResponse<Boolean> unSubscribe(SubscribeResourceReqVO subscribeResourceReqVO) {
        AssertUtils.isNotNull(subscribeResourceReqVO.getResourceType(), PARAM_ERROR.getMessage());
        AssertUtils.isNotNull(subscribeResourceReqVO.getResourceName(), PARAM_ERROR.getMessage());
        LambdaUpdateWrapper<SubscribeResourcePO> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(SubscribeResourcePO::getResourceName, subscribeResourceReqVO.getResourceName());
        updateWrapper.eq(SubscribeResourcePO::getResourceType, subscribeResourceReqVO.getResourceType());
        updateWrapper.eq(SubscribeResourcePO::getUserId, UserUtil.getUserId());
        return BaseResponse.build(this.getBaseMapper().delete(updateWrapper) > 0);
    }

    @Override
    public List<SubscribeResourcePO> batchQuery(List<String> resourceNameList, String resourceType, Long userId) {
        LambdaQueryWrapper<SubscribeResourcePO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SubscribeResourcePO::getResourceType, resourceType);
        queryWrapper.in(SubscribeResourcePO::getResourceName, resourceNameList);
        queryWrapper.eq(SubscribeResourcePO::getUserId, userId);
        return this.getBaseMapper().selectList(queryWrapper);
    }

    @Override
    public BaseResponse<List<String>> labelsType(ResourceTypeEnum resourceType) {
        List<String> resourceNameList = new ArrayList<>();
        if (ResourceTypeEnum.DUBBO_API.equals(resourceType)) {
            resourceNameList = apmIndexService.queryAllDubboMetricServiceName().stream().sorted().collect(Collectors.toList());
        } else if (ResourceTypeEnum.HTTP_URL.equals(resourceType)) {
            resourceNameList = apmIndexService.queryAllHttpMetricServiceName().stream().sorted().collect(Collectors.toList());
        } else if (ResourceTypeEnum.SERVICE_NAME.equals(resourceType)) {
            resourceNameList.add(AlertDispatcherConstants.ALL_SERVICE_NAME);
        }
        return BaseResponse.build(resourceNameList);
    }

    public BasePageData<SubscribeResourceRespBO> queryAllServiceName(SubscribeResourceReqVO subscribeResourceReqVO) {
        Set<String> allServices = new TreeSet<>();
        List<String> httpServices = apmIndexService.queryAllHttpMetricServiceName();
        List<String> dubboServices = apmIndexService.queryAllDubboMetricServiceName();
        if (httpServices != null) {
            allServices.addAll(httpServices);
        }
        if (dubboServices != null) {
            allServices.addAll(dubboServices);
        }
        String keyword = StringUtils.trimToEmpty(subscribeResourceReqVO.getResourceName()).toLowerCase(Locale.ROOT);
        List<String> filtered = allServices.stream()
                .filter(StringUtils::isNotBlank)
                .filter(name -> keyword.isEmpty() || name.toLowerCase(Locale.ROOT).contains(keyword))
                .collect(Collectors.toList());
        int pageSize = Math.max(1, subscribeResourceReqVO.getPageSize());
        int pageNo = Math.max(1, subscribeResourceReqVO.getPageNo());
        int fromIndex = Math.min((pageNo - 1) * pageSize, filtered.size());
        int toIndex = Math.min(fromIndex + pageSize, filtered.size());
        List<SubscribeResourceRespBO> pageItems = new ArrayList<>();
        for (String serviceName : filtered.subList(fromIndex, toIndex)) {
            SubscribeResourceRespBO respBO = new SubscribeResourceRespBO();
            respBO.setResourceName(serviceName);
            respBO.setResourceType(ResourceTypeEnum.SERVICE_NAME.name());
            pageItems.add(respBO);
        }
        return new BasePageData<>(toIndex < filtered.size(), pageItems, (long) filtered.size());
    }


    private BasePageData<SubscribeResourceRespBO> queryResourceFromCache(SubscribeResourceReqVO subscribeResourceReqVO) {
        RList<SubscribeResourceRespBO> strategyConfigRedissonList;
        ResourceTypeEnum queryType = ResourceTypeEnum.of(subscribeResourceReqVO.getResourceType());
        if (ResourceTypeEnum.DUBBO_API.equals(queryType)) {
            strategyConfigRedissonList = redisson.getList(DUBBO_API_CACHE.format(String.valueOf(subscribeResourceReqVO.getResourceNameLabel())), JsonJacksonCodec.INSTANCE);
        } else {
            strategyConfigRedissonList = redisson.getList(HTTP_URI_CACHE.format(String.valueOf(subscribeResourceReqVO.getResourceNameLabel())), JsonJacksonCodec.INSTANCE);
        }
        List<SubscribeResourceRespBO> subscribeResourceDataList = new ArrayList<>();
        boolean listCacheIsEmpty = strategyConfigRedissonList == null || strategyConfigRedissonList.size() == 0;
        if (listCacheIsEmpty) {
            List<SubscribeResourceRespBO> dubboApiResourceList = this.queryFromPrometheus(subscribeResourceReqVO.getResourceNameLabel(), queryType);
            List<List<SubscribeResourceRespBO>> subscribeResourBatchList = Lists.partition(dubboApiResourceList, AlertDispatcherConstants.REDIS_LIST_BATCH_VISIT_SIZE);
            for (List<SubscribeResourceRespBO> subscribeResourceRespVOList : subscribeResourBatchList) {
                strategyConfigRedissonList.addAll(subscribeResourceRespVOList);
            }
            strategyConfigRedissonList.expire(5, TimeUnit.MINUTES);
            log.info("写入redisList中{}", strategyConfigRedissonList.size());
        }
        int cacheSize = strategyConfigRedissonList.size();
        int takeTimes = (int) Math.ceil((double) cacheSize / AlertDispatcherConstants.REDIS_LIST_BATCH_VISIT_SIZE);
        for (int i = 1; i <= takeTimes; i++) {
            subscribeResourceDataList.addAll(strategyConfigRedissonList.range((i - 1) * AlertDispatcherConstants.REDIS_LIST_BATCH_VISIT_SIZE, i * AlertDispatcherConstants.REDIS_LIST_BATCH_VISIT_SIZE));
        }
        return LocalPageUtils.subListAndFuzzySearch(subscribeResourceDataList, subscribeResourceReqVO.getPageNo(), subscribeResourceReqVO.getPageSize(), new Predicate<SubscribeResourceRespBO>() {
            @Override
            public boolean test(SubscribeResourceRespBO subscribeResourceRespBO) {
                String searchContent = subscribeResourceReqVO.getResourceName();
                if (StringUtils.isBlank(searchContent)) {
                    return true;
                }
                return subscribeResourceRespBO.getResourceName().contains(searchContent);
            }
        });
    }

    private List<SubscribeResourceRespBO> queryFromPrometheus(String serviceName, ResourceTypeEnum resourceTypeEnum) {
        boolean isDubboApi = ResourceTypeEnum.DUBBO_API.equals(resourceTypeEnum);
        String querySql = "";
        if (isDubboApi) {
            querySql = apolloApplicationConfig.getQueryDubboUrlRule().replaceAll(AlertDispatcherConstants.SERVICE_NAME_PROMQL, serviceName);
        } else {
            querySql = apolloApplicationConfig.getQueryHttpUrlRule().replaceAll(AlertDispatcherConstants.SERVICE_NAME_PROMQL, serviceName);
        }
        long currentSecond = System.currentTimeMillis() / 1000;
        PrometheusReqBO prometheusReqBO = new PrometheusReqBO();
        prometheusReqBO.setQuery(querySql);
        prometheusReqBO.setStart(currentSecond - (2 * 3600 * 24));
        prometheusReqBO.setEnd(currentSecond);
        APMIndexRespBO apmIndexRespBO = prometheusService.query(prometheusReqBO, APMIndexRespBO.class);
        List<SubscribeResourceRespBO> subscribeResourceRespBOList = new ArrayList<>();
        if (apmIndexRespBO.isSuccess()) {
            List<APMIndexRespBO.Result> resultList = apmIndexRespBO.getData().getResult();
            resultList.stream().filter(result -> result.getMetric() != null).map(APMIndexRespBO.Result::getMetric).forEach(metric -> {
                if (isDubboApi) {
                    subscribeResourceRespBOList.add(new SubscribeResourceRespBO(metric.getDubboInterface() + "#" + metric.getDubboMethod(), ResourceTypeEnum.DUBBO_API.name()));
                } else {
                    subscribeResourceRespBOList.add(new SubscribeResourceRespBO(metric.getServiceName() + "#" + metric.getHttpRoute(), ResourceTypeEnum.HTTP_URL.name()));
                }
            });
        }
        return subscribeResourceRespBOList;
    }


}
