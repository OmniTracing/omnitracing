package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.common.enums.AlertStrategyStatusEnum;
import io.omnitracing.alerthub.common.enums.AlertStrategyTypeEnum;
import io.omnitracing.alerthub.repository.domain.AlertStrategyConfigPO;
import io.omnitracing.alerthub.repository.mapper.AlertStrategyConfigMapper;
import io.omnitracing.alerthub.service.AlertStrategyConfigService;
import io.omnitracing.alerthub.util.AlertDispatchScriptUtils;
import io.omnitracing.alerthub.util.AssertUtils;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RList;
import org.redisson.api.RedissonClient;
import org.redisson.codec.JsonJacksonCodec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static io.omnitracing.alerthub.cache.CacheKey.STRATEGY_CONFIG_CACHE;

/**
 * @create 2023/12/27 11:19
 * @description 告警策略配置service
 */
@Service
@Slf4j
public class AlertStrategyConfigServiceImpl implements AlertStrategyConfigService {

    @Autowired
    private AlertStrategyConfigMapper alertStrategyConfigMapper;
    @Resource
    private RedissonClient redisson;

    private static final String EXT_TRIGGER_DAY_OF_WEEK = "extTriggerDayOfWeek";
    private static final String EXT_TRIGGER_TIME_OF_DAY = "extTriggerTimeOfDay";

    @Override
    public AlertStrategyConfigPO match(ActiveIncident activeIncident) {
        try {
            List<AlertStrategyConfigPO> alertStrategyConfigPOList = this.queryValidStrategyByGroupId(activeIncident.getGroupId(), AlertStrategyTypeEnum.GLOBAL.getCode());
            if (CollectionUtils.isNotEmpty(alertStrategyConfigPOList)) {
                JSONObject jsonObject = JSON.parseObject(JSON.toJSONString(activeIncident));
                jsonObject.put(EXT_TRIGGER_DAY_OF_WEEK, getTodayOfWeek());
                jsonObject.put(EXT_TRIGGER_TIME_OF_DAY, getCurrentHourMinute());

                for (AlertStrategyConfigPO alertStrategyConfigPO : alertStrategyConfigPOList) {
                    String strategyScript = alertStrategyConfigPO.getStrategyScript();
                    String input = jsonObject.toJSONString();
                    boolean isMatch = AlertDispatchScriptUtils.match(strategyScript, input);
                    if (isMatch) {
                        log.info("isMatch is {},strategyId is {}, input is {}", isMatch, alertStrategyConfigPO.getStrategyId(), input);
                        return alertStrategyConfigPO;
                    }
                }
            }
        } catch (Exception e) {
            log.error("策略匹配异常，activeIncident is {},error:", JSON.toJSONString(activeIncident),e);
        }
        return null;
    }

    @Override
    public List<AlertStrategyConfigPO> queryByGroupId(Long groupId, List<Integer> statusList, Integer type) {
        LambdaQueryWrapper<AlertStrategyConfigPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AlertStrategyConfigPO::getGroupId, groupId);
        queryWrapper.in(AlertStrategyConfigPO::getStatus, statusList);
        // 未传type时默认查询全局策略
        queryWrapper.eq(AlertStrategyConfigPO::getType, type == null ? AlertStrategyTypeEnum.GLOBAL.getCode() : type);
        queryWrapper.orderByAsc(AlertStrategyConfigPO::getOrderNo);
        return alertStrategyConfigMapper.selectList(queryWrapper);
    }

    @Override
    public List<AlertStrategyConfigPO> queryValidStrategyByGroupId(Long groupId, Integer type) {
        RList<AlertStrategyConfigPO> strategyConfigList = redisson.getList(STRATEGY_CONFIG_CACHE.format(String.valueOf(groupId)), JsonJacksonCodec.INSTANCE);
        List<AlertStrategyConfigPO> cacheList = strategyConfigList.range(0, 1000);
        if (CollectionUtils.isNotEmpty(cacheList)) {
            return cacheList;
        }

        List<AlertStrategyConfigPO> alertStrategyConfigPOList = this.queryByGroupId(groupId, Arrays.asList(AlertStrategyStatusEnum.VALID.getCode()), type);
        if (CollectionUtils.isNotEmpty(alertStrategyConfigPOList)) {
            strategyConfigList.expire(30, TimeUnit.MINUTES);
            strategyConfigList.addAll(alertStrategyConfigPOList);
        }

        return alertStrategyConfigPOList;
    }

    @Override
    public Integer queryMaxOrderNo(Integer groupId, Integer type) {
        LambdaQueryWrapper<AlertStrategyConfigPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.select(AlertStrategyConfigPO::getOrderNo);
        queryWrapper.eq(AlertStrategyConfigPO::getGroupId, groupId);
        // 未传type时默认查询全局策略
        queryWrapper.eq(AlertStrategyConfigPO::getType, type == null ? AlertStrategyTypeEnum.GLOBAL.getCode() : type);
        queryWrapper.orderByDesc(AlertStrategyConfigPO::getOrderNo);
        queryWrapper.last("limit 1");
        AlertStrategyConfigPO record = alertStrategyConfigMapper.selectOne(queryWrapper);
        if (record == null) {
            return 0;
        }
        return record.getOrderNo();
    }

    @Override
    public AlertStrategyConfigPO queryByStrategyId(Long strategyId) {
        LambdaQueryWrapper<AlertStrategyConfigPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AlertStrategyConfigPO::getStrategyId, strategyId);
        return alertStrategyConfigMapper.selectOne(queryWrapper);
    }


    @Override
    public AlertStrategyConfigPO addOne(AlertStrategyConfigPO alertStrategyConfigPO) {
        AssertUtils.isNotNull(alertStrategyConfigPO.getGroupId(),"组别id不能为空");
        alertStrategyConfigMapper.insert(alertStrategyConfigPO);
        this.removeGroupStrategyCache(alertStrategyConfigPO.getGroupId());
        return alertStrategyConfigPO;
    }

    @Override
    public boolean updateByStrategyId(AlertStrategyConfigPO alertStrategyConfigPO) {
        AssertUtils.isNotNull(alertStrategyConfigPO.getGroupId(),"组别id不能为空");
        LambdaUpdateWrapper<AlertStrategyConfigPO> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(AlertStrategyConfigPO::getStrategyId, alertStrategyConfigPO.getStrategyId());
        alertStrategyConfigMapper.update(alertStrategyConfigPO, updateWrapper);
        return removeGroupStrategyCache(alertStrategyConfigPO.getGroupId());
    }

    @Override
    public boolean removeGroupStrategyCache(Long groupId) {
        return redisson.getBucket(STRATEGY_CONFIG_CACHE.format(String.valueOf(groupId)), JsonJacksonCodec.INSTANCE).delete();
    }

    @Override
    public List<AlertStrategyConfigPO> queryByTemplate(Long templateId) {
        LambdaQueryWrapper<AlertStrategyConfigPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AlertStrategyConfigPO::getTemplateId,templateId);
        return alertStrategyConfigMapper.selectList(queryWrapper);
    }

    /**
     * 获取今天是周几
     *
     * @return
     */
    private static int getTodayOfWeek() {
        Calendar calendar = Calendar.getInstance();
        //外国是从星期天开始算一周的开始，所以中国的星期计算要减去1
        //1:星期一 ，2:星期二 ...
        return calendar.get(Calendar.DAY_OF_WEEK) - 1;
    }

    /**
     * 获取当前的时间
     *
     * @return
     */
    private static String getCurrentHourMinute() {
        SimpleDateFormat formatter = new SimpleDateFormat("HHmm");
        return formatter.format(new Date(System.currentTimeMillis()));
    }
}
