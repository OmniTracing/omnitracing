package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.omnitracing.alerthub.repository.domain.UserGroupPO;
import io.omnitracing.alerthub.repository.mapper.UserGroupMapper;
import io.omnitracing.alerthub.service.UserGroupService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @create 2024/1/12 14:30
 * @description
 */
@Service
public class UserGroupServiceImpl implements UserGroupService {

    @Autowired
    private UserGroupMapper userGroupMapper;

    @Override
    public List<UserGroupPO> queryAll() {
        return userGroupMapper.selectList(new LambdaQueryWrapper<>());
    }

    @Override
    public Map<Integer,UserGroupPO> queryInGroupId(Collection<Long> userGroupIdList) {
        LambdaQueryWrapper<UserGroupPO> lambdaQueryWrapper = new LambdaQueryWrapper();
        List<UserGroupPO> userGroupPOS = userGroupMapper.selectBatchIds(userGroupIdList);
        return userGroupPOS.stream().collect(Collectors.toMap(UserGroupPO::getId,item->item));
    }

    @Override
    public UserGroupPO queryByQywxGroupId(Integer qywxGroupId) {
        LambdaQueryWrapper<UserGroupPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserGroupPO::getQywxGroupId, qywxGroupId);
        queryWrapper.last("limit 1");
        return userGroupMapper.selectOne(queryWrapper);
    }

}
