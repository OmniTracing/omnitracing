package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.repository.domain.BusiGroupMemberPO;

import java.util.List;
import java.util.Map;

/**
 * @create 2024/2/29 16:16
 * @description
 */
public interface BusiGroupMemberService {

    /**
     * 查询的企业微信组别id转换为对应的业务组别id
     *
     * @param qywxGroupId
     * @return
     */
    List<Long> transformBizGroupId(Integer qywxGroupId);

    /**
     * 根据bizGroupId 查询业务组的团队人员
     * @param bizGroupId
     * @return
     */
    List<Long> queryByBizGroupId(Long bizGroupId);


    /**
     * 查询用户的业务组id
     *
     * @param userId
     * @return
     */
    List<Long> queryBizGroupIdByUserId(Long userId);

    /**
     * 根据用户名查询业务组id
     *
     * @param username
     * @return
     */
    List<Long> queryBizGroupIdByUsername(String username);

    /**
     * 查询所有用户组对应的业务组id
     *
     * @return
     */
    Map<Long,List<BusiGroupMemberPO>> queryAllUserGroupId();

    /**
     * 根据用户组id查询
     *
     * @param userGroupIdList
     * @return
     */
    List<BusiGroupMemberPO> queryByUserGroupId(List<Long> userGroupIdList);

    /**
     * 根据批量业务组id查询
     *
     * @param bizGroupIdList
     * @return
     */
    List<BusiGroupMemberPO> queryInBizGroupIds(List<Long> bizGroupIdList);
}
