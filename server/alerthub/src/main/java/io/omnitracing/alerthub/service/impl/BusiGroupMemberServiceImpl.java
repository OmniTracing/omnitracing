package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.repository.domain.BusiGroupMemberPO;
import io.omnitracing.alerthub.repository.domain.UserGroupMemberPO;
import io.omnitracing.alerthub.repository.domain.UserGroupPO;
import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.repository.mapper.BusiGroupMemberMapper;
import io.omnitracing.alerthub.service.BusiGroupMemberService;
import io.omnitracing.alerthub.service.UserGroupMemberService;
import io.omnitracing.alerthub.service.UserGroupService;
import io.omnitracing.alerthub.service.UserService;
import io.omnitracing.alerthub.util.AssertUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @create 2024/2/29 16:16
 * @description
 */
@Service
@Slf4j
public class BusiGroupMemberServiceImpl extends ServiceImpl<BusiGroupMemberMapper, BusiGroupMemberPO> implements BusiGroupMemberService {

    @Autowired
    private UserGroupService userGroupService;
    @Autowired
    private UserGroupMemberService userGroupMemberService;
    @Autowired
    private UserService userService;

    @Override
    public List<Long> transformBizGroupId(Integer qywxGroupId) {
        UserGroupPO userGroupPO = userGroupService.queryByQywxGroupId(qywxGroupId);
        if (userGroupPO == null) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<BusiGroupMemberPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(BusiGroupMemberPO::getUserGroupId, userGroupPO.getId());
        List<BusiGroupMemberPO> resultList = this.getBaseMapper().selectList(queryWrapper);
        return resultList.stream().map(BusiGroupMemberPO::getBusiGroupId).collect(Collectors.toList());
    }

    @Override
    public List<Long> queryByBizGroupId(Long bizGroupId) {
        LambdaQueryWrapper<BusiGroupMemberPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(BusiGroupMemberPO::getBusiGroupId, bizGroupId);
        List<BusiGroupMemberPO> busiGroupMemberPOS = this.getBaseMapper().selectList(queryWrapper);
        if (CollectionUtils.isEmpty(busiGroupMemberPOS)) {
            return Collections.emptyList();
        }
        List<Long> userGroupIdList = busiGroupMemberPOS.stream().map(item -> item.getUserGroupId()).collect(Collectors.toList());
        if(CollectionUtils.isEmpty(userGroupIdList)) {
            return Collections.emptyList();
        }
        List<UserGroupMemberPO> userGroupMemberPOS = userGroupMemberService.queryInGroupId(userGroupIdList);
        if (CollectionUtils.isEmpty(userGroupMemberPOS)) {
            return Collections.emptyList();
        }
        List<Long> userIdList = userGroupMemberPOS.stream().map(item -> item.getUserId()).collect(Collectors.toList());
        return userIdList;
    }

    @Override
    public List<Long> queryBizGroupIdByUserId(Long userId) {
        List<UserGroupMemberPO> userGroupMemberPOS = userGroupMemberService.queryByUserId(userId);
        List<Long> groupIdList = userGroupMemberPOS.stream().map(userGroupMemberPO -> userGroupMemberPO.getGroupId()).collect(Collectors.toList());
        if(CollectionUtils.isEmpty(groupIdList)){
            return Collections.emptyList();
        }
        QueryWrapper<BusiGroupMemberPO> queryWrapper = new QueryWrapper<>();
        queryWrapper.select("DISTINCT busi_group_id");
        queryWrapper.in("user_group_id", groupIdList);
        List<BusiGroupMemberPO> resultList = this.getBaseMapper().selectList(queryWrapper);
        return resultList.stream().map(busiGroupMemberPO -> busiGroupMemberPO.getBusiGroupId()).collect(Collectors.toList());
    }

    @Override
    public List<Long> queryBizGroupIdByUsername(String username) {
        UserPO userPO = userService.queryByUsername(username);
        if (userPO == null) {
            return Collections.emptyList();
        }
        return this.queryBizGroupIdByUserId(userPO.getId());
    }

    @Override
    public Map<Long, List<BusiGroupMemberPO>> queryAllUserGroupId() {
        List<BusiGroupMemberPO> busiGroupMemberPOS = this.getBaseMapper().selectList(new LambdaQueryWrapper<>());
        return busiGroupMemberPOS.stream().collect(Collectors.groupingBy(BusiGroupMemberPO::getUserGroupId));
    }

    @Override
    public List<BusiGroupMemberPO> queryByUserGroupId(List<Long> userGroupIdList) {
        if(CollectionUtils.isEmpty(userGroupIdList)) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<BusiGroupMemberPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(BusiGroupMemberPO::getUserGroupId, userGroupIdList);
        return this.getBaseMapper().selectList(queryWrapper);
    }

    @Override
    public List<BusiGroupMemberPO> queryInBizGroupIds(List<Long> bizGroupIdList) {
        if(CollectionUtils.isEmpty(bizGroupIdList)) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<BusiGroupMemberPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(BusiGroupMemberPO::getBusiGroupId,bizGroupIdList);
        return this.getBaseMapper().selectList(queryWrapper);
    }
}
