package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.repository.domain.BizGroupPO;
import io.omnitracing.alerthub.repository.mapper.BizGroupMapper;
import io.omnitracing.alerthub.service.BizGroupService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * @create 2024/4/1 10:49
 */
@Service
public class BizGroupServiceImpl extends ServiceImpl<BizGroupMapper, BizGroupPO> implements BizGroupService {

    /**
     * 缓存
     */
    private LoadingCache<String, BizGroupPO> cache = Caffeine.newBuilder()
            .maximumSize(10000L)
            .expireAfterWrite(30L, TimeUnit.MINUTES)
            .refreshAfterWrite(1L, TimeUnit.MINUTES)
            .build(key -> null);

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    /**
     * 通过业务名字查询
     *
     * @param name
     * @return
     */
    @Override
    public BizGroupPO getByGroupName(String name) {
        if (StringUtils.isBlank(name)) {
            return null;
        }
        return cache.get(name, key -> {
                    BizGroupPO bizGroup = this.getOne(new LambdaQueryWrapper<BizGroupPO>()
                            .eq(BizGroupPO::getName, name), false);
                    if (bizGroup == null) {
                        bizGroup = new BizGroupPO();
                        bizGroup.setId(apolloApplicationConfig.getDefaultGroupId());
                    }
                    return bizGroup;

                }
        );
    }

    @Override
    public BizGroupPO getByProjectId(Integer projectId) {
        return this.getOne(new LambdaQueryWrapper<BizGroupPO>().eq(BizGroupPO::getProjectId, projectId).last("limit 1"));
    }
}
