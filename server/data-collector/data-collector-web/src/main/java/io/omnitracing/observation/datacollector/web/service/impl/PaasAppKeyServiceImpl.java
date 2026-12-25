package io.omnitracing.observation.datacollector.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyAddReq;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyPageReq;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyUpdateReq;
import io.omnitracing.observation.datacollector.enums.ConfigStatusEnum;
import io.omnitracing.observation.datacollector.web.mapper.PaasAppKeyMapper;
import io.omnitracing.observation.datacollector.web.model.PaasAppKeyPO;
import io.omnitracing.observation.datacollector.web.service.PaasAppKeyService;
import io.omnitracing.observation.datacollector.web.util.AssertUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

/**
 * @description 针对表【hub_paas_app_key(paas应用密钥表)】的数据库操作Service实现
 * @createDate 2024-11-27 17:14:40
 */
@Service
public class PaasAppKeyServiceImpl extends ServiceImpl<PaasAppKeyMapper, PaasAppKeyPO> implements PaasAppKeyService {

    /**
     * 默认业务组ID
     */
    private final Long defaultGroupId = 0L;

    @Override
    public PaasAppKeyPO insert(PaasAppKeyAddReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        AssertUtils.isNotNull(req.getGroupId(), "业务组ID不能为空");
        PaasAppKeyPO insert = new PaasAppKeyPO();
        BeanUtils.copyProperties(req, insert);
        insert.setStatus(ConfigStatusEnum.ENABLED.getCode());
        insert.setCreateBy(req.getCreateBy());
        // save
        boolean save = this.save(insert);
        AssertUtils.isTrue(save, "新增失败");
        return insert;
    }

    @Override
    public PaasAppKeyPO update(PaasAppKeyUpdateReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        AssertUtils.isNotNull(req.getId(), "id不能为空");
        // 判断是否存在
        PaasAppKeyPO exist = this.getById(req.getId());
        AssertUtils.isNotNull(exist, "信息不存在");
        // update
        PaasAppKeyPO update = new PaasAppKeyPO();
        BeanUtils.copyProperties(req, update);
        // 更新人
        update.setUpdateBy(req.getUpdateBy());
        boolean success = this.updateById(update);
        AssertUtils.isTrue(success, "更新失败");
        return this.getById(req.getId());
    }

    @Override
    public void delete(Long id, String operator) {
        AssertUtils.isNotNull(id, "id不能为空");
        // 判断是否存在
        PaasAppKeyPO exist = this.getById(id);
        AssertUtils.isNotNull(exist, "信息不存在");
        // delete
        boolean success = this.removeById(id);
        AssertUtils.isTrue(success, "删除失败");
    }

    @Override
    public PaasAppKeyPO addOrUpdateDefaultAppKey(String secretId, String secretKey, String endpoint) {
        PaasAppKeyPO paasAppKey = this.queryDefaultAppKey(secretId);
        if (paasAppKey == null) {
            PaasAppKeyAddReq req = new PaasAppKeyAddReq()
                    .setEndpoint(endpoint)
                    .setSecretId(secretId)
                    .setSecretKey(secretKey)
                    .setGroupId(defaultGroupId)
                    .setName("默认");
            this.insert(req);
        } else {
            PaasAppKeyUpdateReq req = new PaasAppKeyUpdateReq();
            req.setId(paasAppKey.getId());
            req.setEndpoint(endpoint);
            req.setSecretId(secretId);
            req.setSecretKey(secretKey);
            this.update(req);
        }
        return paasAppKey;
    }

    @Override
    public PaasAppKeyPO queryDefaultAppKey(String secretId) {
        return this.getOne(new LambdaQueryWrapper<PaasAppKeyPO>()
                .eq(PaasAppKeyPO::getStatus, ConfigStatusEnum.ENABLED.getCode())
                .eq(PaasAppKeyPO::getSecretId, secretId)
                // 默认 group id 为0
                .eq(PaasAppKeyPO::getGroupId, defaultGroupId)
                .orderByDesc(PaasAppKeyPO::getId)
                .last("limit 1")
        );
    }

    @Override
    public Page<PaasAppKeyPO> page(PaasAppKeyPageReq req) {
        if (req == null) {
            return null;
        }
        AssertUtils.isNotNull(req.getGroupId(), "业务组ID不能为空");
        return this.page(new Page<>(req.getPageNo(), req.getPageSize()), new LambdaQueryWrapper<PaasAppKeyPO>()
                .eq(req.getGroupId() != null, PaasAppKeyPO::getGroupId, req.getGroupId())
                .eq(StringUtils.isNotBlank(req.getName()), PaasAppKeyPO::getName, req.getName())
                .eq(StringUtils.isNotBlank(req.getStatus()), PaasAppKeyPO::getStatus, req.getStatus())
                .eq(StringUtils.isNotBlank(req.getSecretId()), PaasAppKeyPO::getSecretId, req.getSecretId())
                .orderByDesc(PaasAppKeyPO::getId)
        );
    }
}

