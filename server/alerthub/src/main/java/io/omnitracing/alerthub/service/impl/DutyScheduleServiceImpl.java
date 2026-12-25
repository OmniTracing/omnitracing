package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.common.enums.ConfigStatusEnum;
import io.omnitracing.alerthub.repository.domain.HubDutySchedulePO;
import io.omnitracing.alerthub.repository.mapper.HubDutyScheduleMapper;
import io.omnitracing.alerthub.service.DutyScheduleService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.req.DutyScheduleAddReq;
import io.omnitracing.alerthub.web.controller.req.DutySchedulePageReq;
import io.omnitracing.alerthub.web.controller.resp.HubDutyScheduleVO;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @createDate 2024-09-09 10:36:13
 */
@Service
public class DutyScheduleServiceImpl extends ServiceImpl<HubDutyScheduleMapper, HubDutySchedulePO> implements DutyScheduleService {

    @Override
    public HubDutySchedulePO insert(DutyScheduleAddReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        AssertUtils.isNotNull(req.getGroupId(), "业务组ID不能为空");
        HubDutySchedulePO insert = new HubDutySchedulePO();
        BeanUtils.copyProperties(req, insert);
        insert.setStatus(ConfigStatusEnum.ENABLED.getCode());
        insert.setCreateBy(UserUtil.getUsername());
        insert.setUpdateBy(UserUtil.getUsername());
        // save
        boolean save = this.save(insert);
        AssertUtils.isTrue(save, "新增值班失败");
        return insert;
    }

    @Override
    public HubDutySchedulePO update(DutyScheduleAddReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        AssertUtils.isNotNull(req.getId(), "id不能为空");
        // 判断是否存在
        HubDutySchedulePO exist = this.getById(req.getId());
        AssertUtils.isNotNull(exist, "值班不存在");
        // update
        HubDutySchedulePO update = new HubDutySchedulePO();
        BeanUtils.copyProperties(req, update);
        // 更新人
        update.setUpdateBy(UserUtil.getUsername());
        // groupId不能更新
        update.setGroupId(null);
        boolean success = this.updateById(update);
        AssertUtils.isTrue(success, "更新失败");
        return this.getById(req.getId());
    }

    @Override
    public void delete(Long id) {
        AssertUtils.isNotNull(id, "id不能为空");
        // 判断是否存在
        HubDutySchedulePO exist = this.getById(id);
        AssertUtils.isNotNull(exist, "值班不存在");
        // delete
        boolean success = this.removeById(id);
        AssertUtils.isTrue(success, "删除失败");
    }

    @Override
    public List<HubDutySchedulePO> listEnabled(List<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return Collections.emptyList();
        }
        return this.list(new LambdaQueryWrapper<HubDutySchedulePO>()
                .eq(HubDutySchedulePO::getStatus, ConfigStatusEnum.ENABLED.getCode())
                .in(HubDutySchedulePO::getId, ids));
    }

    @Override
    public List<HubDutySchedulePO> listLastSchedule(Long groupId) {
        if (groupId == null) {
            return Collections.emptyList();
        }
        return this.list(new LambdaQueryWrapper<HubDutySchedulePO>()
                .eq(HubDutySchedulePO::getGroupId, groupId)
                .orderByDesc(HubDutySchedulePO::getId)
                .last("limit 100"));
    }

    @Override
    public Page<HubDutyScheduleVO> page(DutySchedulePageReq req) {
        if (req == null) {
            return null;
        }
        Page<HubDutySchedulePO> page = this.page(new Page<>(req.getPageNo(), req.getPageSize()), new LambdaQueryWrapper<HubDutySchedulePO>()
                .eq(req.getGroupId() != null, HubDutySchedulePO::getGroupId, req.getGroupId())
                .eq(StringUtils.isNotBlank(req.getStatus()), HubDutySchedulePO::getStatus, req.getStatus())
                .eq(StringUtils.isNotBlank(req.getName()), HubDutySchedulePO::getName, req.getName())
                .orderByDesc(HubDutySchedulePO::getId)
        );
        Page<HubDutyScheduleVO> list = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<HubDutyScheduleVO> voList = page.getRecords().stream().map(HubDutySchedulePO::model2vo).collect(Collectors.toList());
        list.setRecords(voList);
        return list;
    }
}




