package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.repository.domain.AlertDatasourcePO;
import io.omnitracing.alerthub.repository.mapper.HubAlertDatasourceMapper;
import io.omnitracing.alerthub.service.AlertDatasourceService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.resp.IntegrationDatasourceVO;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

/**
 * @description 针对表【hub_alert_datasource(告警集成类型)】的数据库操作Service实现
 * @createDate 2024-03-14 19:48:12
 */
@Service
public class AlertDatasourceServiceImpl extends ServiceImpl<HubAlertDatasourceMapper, AlertDatasourcePO> implements AlertDatasourceService {


    @Override
    public List<AlertDatasourcePO> listAll() {
        return this.list();
    }

    @Override
    public AlertDatasourcePO getByType(String type) {
        if (StringUtils.isBlank(type)) {
            return null;
        }
        return this.getOne(new LambdaQueryWrapper<>(new AlertDatasourcePO())
                        .eq(AlertDatasourcePO::getType, type)
                        .orderByDesc(AlertDatasourcePO::getId)
                , false);
    }

    @Override
    public AlertDatasourcePO insert(IntegrationDatasourceVO vo) {
        AlertDatasourcePO po = new AlertDatasourcePO();
        BeanUtils.copyProperties(vo, po);
        po.setCreateAt(new Date());
        po.setUpdateAt(new Date());
        po.setCreateBy(UserUtil.getUsername());
        po.setUpdateBy(UserUtil.getUsername());
        po.setId(null);
        // 新增
        boolean save = this.save(po);
        AssertUtils.isTrue(save, "保存失败");
        return po;
    }

    @Override
    public void update(IntegrationDatasourceVO vo) {
        AssertUtils.isNotNull(vo, "内容不能为空");
        AssertUtils.isNotNull(vo.getId(), "ID不能为空");
        // 判断是否存在
        AlertDatasourcePO exist = this.getById(vo.getId());
        AssertUtils.isNotNull(exist, "更新内容不存在");
        // 拷贝属性
        AlertDatasourcePO po = new AlertDatasourcePO();
        BeanUtils.copyProperties(vo, po);
        po.setUpdateAt(new Date());
        po.setUpdateBy(UserUtil.getUsername());
        // 不允许更新
        po.setCreateBy(null);
        po.setCreateAt(null);
        this.updateById(po);
    }

    @Override
    public void delete(Long id) {
        AssertUtils.isNotNull(id, "ID不能为空");
        AlertDatasourcePO exist = this.getById(id);
        AssertUtils.isNotNull(exist, "更新内容不存在");
        boolean success = this.removeById(id);
        AssertUtils.isTrue(success, "删除失败");
    }
}




