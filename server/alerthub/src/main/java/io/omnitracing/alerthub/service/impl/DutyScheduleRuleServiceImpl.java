package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.repository.domain.HubDutySchedulePO;
import io.omnitracing.alerthub.repository.domain.HubDutyScheduleRulePO;
import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.repository.mapper.HubDutyScheduleRuleMapper;
import io.omnitracing.alerthub.service.DutyScheduleRuleService;
import io.omnitracing.alerthub.service.DutyScheduleService;
import io.omnitracing.alerthub.service.UserService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.req.DutyScheduleRuleAddReq;
import io.omnitracing.alerthub.web.controller.req.DutyScheduleRuleReq;
import io.omnitracing.alerthub.web.controller.resp.HubDutyScheduleRuleVO;
import io.omnitracing.alerthub.web.controller.resp.UserVO;
import io.omnitracing.alerthub.util.BeanConvertUtils;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @createDate 2024-09-05 14:53:34
 */
@Service
public class DutyScheduleRuleServiceImpl extends ServiceImpl<HubDutyScheduleRuleMapper, HubDutyScheduleRulePO> implements DutyScheduleRuleService {

    @Autowired
    private DutyScheduleService dutyScheduleService;

    @Autowired
    private UserService userService;

    @Override
    public HubDutyScheduleRulePO insert(DutyScheduleRuleAddReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        AssertUtils.isNotNull(req.getGroupId(), "业务组ID不能为空");
        AssertUtils.isNotNull(req.getScheduleId(), "值班ID不能为空");
        HubDutyScheduleRulePO insert = new HubDutyScheduleRulePO();
        BeanUtils.copyProperties(req, insert);
        // 校验时间
        Date startTime = insert.getStartTime();
        Date endTime = insert.getEndTime();
        AssertUtils.isNotNull(startTime, "开始时间不能为空");
        AssertUtils.isNotNull(endTime, "结束时间不能为空");
        AssertUtils.isTrue(endTime.after(startTime), "开始时间不能晚于结束时间");
        // 值班人员list转换string
        List<Long> userIds = req.getUserIds();
        AssertUtils.isNotEmpty(userIds, "值班人员不能为空");
        insert.setUserIds(StringUtils.join(userIds, ","));
        insert.setCreateBy(UserUtil.getUsername());
        insert.setUpdateBy(UserUtil.getUsername());
        // save
        boolean save = this.save(insert);
        AssertUtils.isTrue(save, "新增值班失败");
        return insert;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HubDutyScheduleRulePO update(DutyScheduleRuleAddReq req) {
        AssertUtils.isNotNull(req, "请求不能为空");
        AssertUtils.isNotNull(req.getId(), "id不能为空");
        // 判断是否存在
        HubDutyScheduleRulePO exist = this.getById(req.getId());
        AssertUtils.isNotNull(exist, "值班不存在");
        // update
        HubDutyScheduleRulePO update = new HubDutyScheduleRulePO();
        BeanUtils.copyProperties(req, update);
        // 更新人
        update.setUpdateBy(UserUtil.getUsername());
        // groupId不能更新
        update.setGroupId(null);
        update.setScheduleId(null);
        // 值班人员
        List<Long> userIds = req.getUserIds();
        if (CollectionUtils.isNotEmpty(userIds)) {
            update.setUserIds(StringUtils.join(userIds, ","));
        }

        boolean success = this.updateById(update);
        AssertUtils.isTrue(success, "更新失败");
        // 校验时间
        exist = this.getById(req.getId());
        AssertUtils.isTrue(exist.getStartTime().before(exist.getEndTime()), "开始时间不能晚于结束时间");
        return exist;
    }

    @Override
    public void delete(Long id) {
        AssertUtils.isNotNull(id, "id不能为空");
        // 判断是否存在
        HubDutyScheduleRulePO exist = this.getById(id);
        AssertUtils.isNotNull(exist, "值班不存在");
        // delete
        boolean success = this.removeById(id);
        AssertUtils.isTrue(success, "删除失败");
    }

    @Override
    public Set<Long> queryOnDutyStaff(List<Long> scheduleIds) {
        if (CollectionUtils.isEmpty(scheduleIds)) {
            return Collections.emptySet();
        }
        List<HubDutySchedulePO> hubDutyScheduleList = dutyScheduleService.listEnabled(scheduleIds);
        if (CollectionUtils.isEmpty(hubDutyScheduleList)) {
            return Collections.emptySet();
        }
        Date now = new Date();
        List<HubDutyScheduleRulePO> list = this.list(new LambdaQueryWrapper<HubDutyScheduleRulePO>()
                .in(HubDutyScheduleRulePO::getScheduleId, hubDutyScheduleList.stream().map(HubDutySchedulePO::getId).collect(Collectors.toList()))
                .le(HubDutyScheduleRulePO::getStartTime, now)
                .ge(HubDutyScheduleRulePO::getEndTime, now));
        if (CollectionUtils.isEmpty(list)) {
            return Collections.emptySet();
        }
        List<HubDutyScheduleRuleVO> scheduleVOList = list.stream().map(HubDutyScheduleRulePO::model2vo).collect(Collectors.toList());
        Set<Long> userIdSet = new HashSet<>();
        for (HubDutyScheduleRuleVO dutyScheduleVO : scheduleVOList) {
            userIdSet.addAll(dutyScheduleVO.getUserIds());
        }
        return userIdSet;
    }

    @Override
    public List<HubDutyScheduleRuleVO> query(DutyScheduleRuleReq req) {

        List<HubDutyScheduleRulePO> list = this.list(new LambdaQueryWrapper<HubDutyScheduleRulePO>()
                .eq(req.getScheduleId() != null, HubDutyScheduleRulePO::getScheduleId, req.getScheduleId())
                .ge(req.getStartTime() != null, HubDutyScheduleRulePO::getStartTime, req.getStartTime())
                .le(req.getStartTime() != null, HubDutyScheduleRulePO::getEndTime, req.getEndTime())
                .eq(req.getGroupId() != null, HubDutyScheduleRulePO::getGroupId, req.getGroupId()));
        if (CollectionUtils.isEmpty(list)) {
            return Collections.emptyList();
        }
        List<HubDutyScheduleRuleVO> voList = list.stream().map(HubDutyScheduleRulePO::model2vo).collect(Collectors.toList());
        // 填充user name
        Set<Long> userIdSet = new HashSet<>();
        voList.forEach(vo -> userIdSet.addAll(vo.getUserIds()));
        List<UserPO> userList = userService.queryByUserIds(userIdSet);
        if(CollectionUtils.isNotEmpty(userList)){
            Map<Long, UserVO> userMap = userList.stream().map(user -> BeanConvertUtils.convert(user, UserVO.class)).collect(Collectors.toMap(UserVO::getId, o -> o));
            for (HubDutyScheduleRuleVO vo : voList) {
                List<UserVO> userVos = new ArrayList<>();
                for (Long userId : vo.getUserIds()) {
                    UserVO user = userMap.get(userId);
                    if (user != null) {
                        userVos.add(user);
                    }
                }
                vo.setUsers(userVos);
            }
        }
        return voList;
    }
}




