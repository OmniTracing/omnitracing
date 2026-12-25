package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.repository.domain.UserGroupMemberPO;

import java.util.List;

/**
 * @create 2024/1/12 14:28
 * @description
 */
public interface UserGroupMemberService {

    /**
     * 用户组id批量查询
     *
     * @param groupIds
     * @return
     */
    List<UserGroupMemberPO> queryInGroupId(List<Long> groupIds);

    /**
     * 根据用户名称查询,一个用户可能关联多个组
     * @return
     */
    List<UserGroupMemberPO> queryByUsername(String username);

    /**
     * 查询用户的团队
     * 根据userid搜索团队信息
     *
     * @param userId
     * @return
     */
    List<UserGroupMemberPO> queryByUserId(Long userId);
}
