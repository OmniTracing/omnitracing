package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.repository.domain.BizGroupPO;
import io.omnitracing.alerthub.repository.domain.BusiGroupMemberPO;
import io.omnitracing.alerthub.repository.domain.UserGroupMemberPO;
import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.repository.mapper.BizGroupMapper;
import io.omnitracing.alerthub.service.*;
import io.omnitracing.alerthub.util.AssertUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @create 2024/3/21 16:52
 * @description
 */
@Service
public class BusiGroupServiceImpl extends ServiceImpl<BizGroupMapper, BizGroupPO> implements BusiGroupService {

    @Autowired
    private UserService userService;
    @Autowired
    private BusiGroupMemberService busiGroupMemberService;
    @Autowired
    private UserGroupMemberService userGroupMemberService;

    @Override
    public List<BizGroupPO> queryAll() {
        return this.getBaseMapper().selectList(new LambdaQueryWrapper<>());
    }

    @Override
    public List<BizGroupPO> queryInIds(List<Long> idList) {
        return this.getBaseMapper().selectBatchIds(idList);
    }

    @Override
    public List<BizGroupPO> queryByUsername(String username) {
        UserPO userPO = userService.queryByUsername(username);
        AssertUtils.isNotNull(userPO, "用户名不能为空");
        List<UserGroupMemberPO> userGroupMemberPOS = userGroupMemberService.queryByUserId(userPO.getId());
        if (CollectionUtils.isEmpty(userGroupMemberPOS)) {
            return Collections.emptyList();
        }
        List<Long> groupIdList = userGroupMemberPOS.stream().map(item -> item.getGroupId()).collect(Collectors.toList());
        List<BusiGroupMemberPO> busiGroupMemberPOS = busiGroupMemberService.queryByUserGroupId(groupIdList);
        if (CollectionUtils.isEmpty(busiGroupMemberPOS)) {
            return Collections.emptyList();
        }
        List<Long> busiGroupIdList = busiGroupMemberPOS.stream().map(BusiGroupMemberPO::getBusiGroupId).collect(Collectors.toList());
        return this.queryInIds(busiGroupIdList);
    }
}
