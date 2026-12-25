package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.repository.domain.AlertTemplateBizGroupPO;
import io.omnitracing.alerthub.repository.domain.AlertTemplatePO;
import io.omnitracing.alerthub.repository.mapper.AlertTemplateBizGroupMapper;
import io.omnitracing.alerthub.service.AlertTemplateBizGroupService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * @create 2024/3/21 15:29
 * @description
 */
@Service
public class AlertTemplateBizGroupServiceImpl extends ServiceImpl<AlertTemplateBizGroupMapper, AlertTemplateBizGroupPO> implements AlertTemplateBizGroupService {

    @Override
    public void deleteByTemplateId(Long templateId) {
        if (templateId == null) {
            return;
        }
        LambdaUpdateWrapper<AlertTemplateBizGroupPO> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(AlertTemplateBizGroupPO::getTemplateId, templateId);
        this.getBaseMapper().delete(updateWrapper);
    }

    @Override
    public void batchAdd(List<AlertTemplateBizGroupPO> alertTemplateBizGroupPOList) {
        this.saveBatch(alertTemplateBizGroupPOList);
    }

    @Override
    public List<Long> queryBizGroupIdByTemplateId(Long templateId) {
        LambdaQueryWrapper<AlertTemplateBizGroupPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.select(AlertTemplateBizGroupPO::getBizGroupId);
        queryWrapper.eq(AlertTemplateBizGroupPO::getTemplateId, templateId);
        List<AlertTemplateBizGroupPO> alertTemplateBizGroupPOS = this.getBaseMapper().selectList(queryWrapper);
        return alertTemplateBizGroupPOS.stream().map(alertTemplateBizGroupPO -> alertTemplateBizGroupPO.getBizGroupId()).collect(Collectors.toList());
    }

    @Override
    public List<AlertTemplateBizGroupPO> queryInBizGroupIdList(List<Long> bizGroupIdList) {
        LambdaQueryWrapper<AlertTemplateBizGroupPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(AlertTemplateBizGroupPO::getBizGroupId, bizGroupIdList);
        return this.getBaseMapper().selectList(queryWrapper);
    }
}
