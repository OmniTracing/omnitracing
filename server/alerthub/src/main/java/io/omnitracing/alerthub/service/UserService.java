package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.web.controller.resp.UserVO;

import java.util.Collection;
import java.util.List;

/**
 * @create 2023/12/27 16:44
 * @description 用户基础服务
 */
public interface UserService {


    /**
     * 单个用户信息查询
     *
     * @param userId
     * @return
     */
    UserPO queryByUserId(Long userId);

    /**
     * 用户名模拟查询
     *
     * @param username
     * @return
     */
    List<UserPO> queryLikeUsername(String username,int limit);

    /**
     * 用户名搜索
     *
     * @param username
     * @return
     */
    UserPO queryByUsername(String username);

    /**
     * 批量查询
     *
     * @param userIds
     * @return
     */
    List<UserPO> queryByUserIds(Collection<Long> userIds);

    /**
     * 用户名批量查询
     *
     * @param usernames
     * @return
     */
    List<UserPO> queryInUserNameList(Collection<String> usernames);

    /**
     * 查询所有可以再夜莺进行配置的用户
     *
     * @return
     */
    List<UserPO> queryAllUser();

    /**
     * 刷新用户缓存
     *
     * @param userId
     * @return
     */
    boolean refreshUserCache(Long userId);


    /**
     * 根据用户名查询批量用户信息
     *
     * @param username
     * @return
     */
    List<UserVO> userListSelection(String username);

    /**
     * 用户信息下拉列表展示
     *
     * @param username
     * @return
     */
    List<UserPO> queryForUserSelection();
}
