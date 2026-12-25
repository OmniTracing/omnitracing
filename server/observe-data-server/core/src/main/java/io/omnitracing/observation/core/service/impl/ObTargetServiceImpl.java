package io.omnitracing.observation.core.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import io.omnitracing.observation.core.mapper.ObTargetMapper;
import io.omnitracing.observation.core.model.ObTarget;
import io.omnitracing.observation.core.service.ObTargetService;
import io.omnitracing.observation.core.utils.RedisUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * @create 2025/11/21 16:20
 * @description TODO
 */
@Service
@Slf4j
public class ObTargetServiceImpl implements ObTargetService {

    @Autowired
    private RedisUtil redisUtil;

    @Autowired
    private ObTargetMapper obTargetMapper;

    Cache<String, String> cache = CacheBuilder.newBuilder().expireAfterWrite(1, TimeUnit.DAYS).build();

    @Override
    public String getObTargetType(String targetId) {
        if (Strings.isEmpty(targetId)) {
            return "";
        }
        try {
            return cache.get(targetId, () -> {
                ObTarget target = obTargetMapper.selectOne(Wrappers.lambdaQuery(ObTarget.class).eq(ObTarget::getTargetId, targetId));
                if (Objects.isNull(target)) {
                    log.warn("getObTarget null, targetId:{}", targetId);
                    return "";
                }
                return target.getTargetType();
            });
        }catch (Exception e){
            log.error("getObTargetType exception,{}, targetType:{}",e.getMessage(), targetId);

        }
        return "";
    }
}
