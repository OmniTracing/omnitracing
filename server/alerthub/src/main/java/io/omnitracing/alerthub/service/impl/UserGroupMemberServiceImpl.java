package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.omnitracing.alerthub.repository.domain.UserGroupMemberPO;
import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.repository.mapper.UserGroupMemberMapper;
import io.omnitracing.alerthub.service.UserGroupMemberService;
import io.omnitracing.alerthub.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.Collections;
import java.util.List;

/**
 * @create 2024/1/12 14:28
 * @description
 */
@Service
public class UserGroupMemberServiceImpl implements UserGroupMemberService {

    @Autowired
    private UserGroupMemberMapper userGroupMemberMapper;
    @Autowired
    private UserService userService;

    @Override
    public List<UserGroupMemberPO> queryInGroupId(List<Long> groupIds) {
        if(CollectionUtils.isEmpty(groupIds)) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<UserGroupMemberPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(UserGroupMemberPO::getGroupId,groupIds);
        return userGroupMemberMapper.selectList(queryWrapper);
    }

    @Override
    public List<UserGroupMemberPO> queryByUsername(String username) {
        UserPO userPO = userService.queryByUsername(username);
        if (userPO == null) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<UserGroupMemberPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserGroupMemberPO::getUserId,userPO.getId());
        return userGroupMemberMapper.selectList(queryWrapper);
    }

    @Override
    public List<UserGroupMemberPO> queryByUserId(Long userId) {
        LambdaQueryWrapper<UserGroupMemberPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserGroupMemberPO::getUserId,userId);
        return userGroupMemberMapper.selectList(queryWrapper);
    }
}
