package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import io.omnitracing.alerthub.repository.domain.AlertDatasourcePO;
import io.omnitracing.alerthub.repository.domain.GroupIntegrationPO;
import io.omnitracing.alerthub.repository.mapper.AlertIntegrationMapper;
import io.omnitracing.alerthub.service.AlertDatasourceService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.req.AlertGroupIntegrationPageReq;
import io.omnitracing.alerthub.web.controller.req.AlertIntegrationConfigEditReq;
import io.omnitracing.alerthub.web.controller.resp.AlertIntegrationConfigVO;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @create 2024/1/10 14:53
 */
@Service
public class AlertIntegrationConfigService extends ServiceImpl<AlertIntegrationMapper, GroupIntegrationPO> {

    @Value("${alert.datasource.webhook:}")
    private String webhook;

    @Autowired
    private AlertDatasourceService alertDatasourceService;

    /**
     * 通过key查询本地缓存
     */
    private LoadingCache<String, GroupIntegrationPO> groupIntegrationCache = Caffeine.newBuilder()
            .maximumSize(10000L)
            .expireAfterWrite(30L, TimeUnit.MINUTES)
            .refreshAfterWrite(1L, TimeUnit.MINUTES)
            .build(key -> this.getBaseMapper().selectOne(new LambdaQueryWrapper<GroupIntegrationPO>()
                    .eq(GroupIntegrationPO::getIntegrationKey, key)
                    .eq(GroupIntegrationPO::getDeleted, "n")
            ));

    /**
     * 通过key查询
     *
     * @param key
     * @return
     */
    public GroupIntegrationPO getByKey(String key) {
        if (StringUtils.isBlank(key)) {
            return null;
        }
        return groupIntegrationCache.get(key);
    }


    /**
     * 通过ID查询
     *
     * @param id
     * @return
     */
    public AlertIntegrationConfigVO get(Long id) {
        if (id == null) {
            return null;
        }
        GroupIntegrationPO po = this.getById(id);
        if (po == null) {
            return null;
        }
        AlertIntegrationConfigVO vo = po.po2vo();
        AlertDatasourcePO datasource = alertDatasourceService.getByType(vo.getDatasourceType());
        if (datasource != null) {
            vo.setDatasourceIcon(datasource.getIcon());
            vo.setDatasourceName(datasource.getName());
        }
        vo.setWebhook(String.format("%s?ik=%s&type=%s&source=%s", webhook, po.getIntegrationKey(), po.getDatasourceType(), po.getDatasourceType()));
        return vo;

    }

    /**
     * 通过groupId查询
     *
     * @param req
     * @return
     */
    public Page<AlertIntegrationConfigVO> page(AlertGroupIntegrationPageReq req) {
        if (req == null) {
            return null;
        }
        Page<GroupIntegrationPO> page = this.page(new Page<>(req.getPageNo(), req.getPageSize()), new LambdaQueryWrapper<GroupIntegrationPO>()
                .eq(req.getGroupId() != null, GroupIntegrationPO::getGroupId, req.getGroupId())
                .eq(StringUtils.isNotBlank(req.getIntegrationName()), GroupIntegrationPO::getIntegrationName, req.getIntegrationName())
                .eq(StringUtils.isNotBlank(req.getDatasourceType()), GroupIntegrationPO::getDatasourceType, req.getDatasourceType())
                .eq(StringUtils.isNotBlank(req.getStatus()), GroupIntegrationPO::getStatus, req.getStatus())
                .orderByDesc(GroupIntegrationPO::getId)
        );
        Page<AlertIntegrationConfigVO> list = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<AlertIntegrationConfigVO> voList = page.getRecords().stream().map(GroupIntegrationPO::po2vo).collect(Collectors.toList());
        for (AlertIntegrationConfigVO vo : voList) {
            vo.setWebhook(String.format("%s?ik=%s&type=%s&source=%s", webhook, vo.getIntegrationKey(), vo.getDatasourceType(), vo.getDatasourceType()));
        }
        list.setRecords(voList);
        return list;
    }

    /**
     * 新增记录
     *
     * @param req
     * @return
     */
    public GroupIntegrationPO insert(AlertIntegrationConfigEditReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        // 拷贝属性
        GroupIntegrationPO entity = new GroupIntegrationPO();
        BeanUtils.copyProperties(req, entity);
        // 生成集成key
        entity.setIntegrationKey(IdWorker.get32UUID());
        entity.setCreateBy(UserUtil.getUsername());
        entity.setUpdateBy(UserUtil.getUsername());
        this.save(entity);
        return entity;
    }


    /**
     * 更新记录
     *
     * @param req
     * @return
     */
    public void update(AlertIntegrationConfigEditReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        AssertUtils.isNotNull(req.getId(), "Id不能为空");
        // 查询是否存在旧记录
        GroupIntegrationPO exist = this.getById(req.getId());
        AssertUtils.isNotNull(exist, "配置不存在");
        // 拷贝属性
        GroupIntegrationPO update = new GroupIntegrationPO();
        BeanUtils.copyProperties(req, update);
        update.setCreateAt(new Date());
        update.setCreateBy(UserUtil.getUsername());
        // 排除不需要更新的字段
        update.setIntegrationKey(null);
        update.setGroupId(null);
        update.setDatasourceType(null);
        update.setCreateBy(null);
        update.setCreateAt(null);
        // 执行更新
        boolean success = this.updateById(update);
        AssertUtils.isTrue(success, "更新失败,id=" + req.getId());
        // 更新缓存，存在分布式问题
        groupIntegrationCache.refresh(exist.getIntegrationKey());
    }

    /**
     * 删除记录
     *
     * @param id
     * @return
     */
    public void delete(Long id) {
        AssertUtils.isNotNull(id, "id不能为空");
        GroupIntegrationPO exist = this.getById(id);
        if (exist == null) {
            return;
        }
        boolean success = this.removeById(id);
        AssertUtils.isTrue(success, "删除失败,id=" + id);
        // 更新缓存，存在分布式问题
        groupIntegrationCache.refresh(exist.getIntegrationKey());
    }
}
