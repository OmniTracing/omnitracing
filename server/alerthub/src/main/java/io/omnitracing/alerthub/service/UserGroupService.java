package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.repository.domain.UserGroupPO;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * @create 2024/1/12 14:28
 * @description
 */
public interface UserGroupService {

    /**
     * 查询所有用户组信息
     *
     * @return
     */
    List<UserGroupPO> queryAll();


    /**
     * 查询所有用户组信息
     * @param userGroupIdList
     *
     * @return
     */
    Map<Integer,UserGroupPO> queryInGroupId(Collection<Long> userGroupIdList);

    /**
     * 根据企业微信组id查询
     *
     * @param qywxGroupId
     * @return
     */
    UserGroupPO queryByQywxGroupId(Integer qywxGroupId);

}
