package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.repository.domain.BusiGroupMemberPO;
import io.omnitracing.alerthub.repository.domain.UserGroupMemberPO;
import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.repository.mapper.UserMapper;
import io.omnitracing.alerthub.service.BusiGroupMemberService;
import io.omnitracing.alerthub.service.BusiGroupService;
import io.omnitracing.alerthub.service.UserGroupMemberService;
import io.omnitracing.alerthub.service.UserService;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.resp.UserVO;
import io.omnitracing.alerthub.util.BeanConvertUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.redisson.api.RBatch;
import org.redisson.api.RBucket;
import org.redisson.api.RBuckets;
import org.redisson.api.RedissonClient;
import org.redisson.codec.JsonJacksonCodec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import javax.annotation.Resource;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static io.omnitracing.alerthub.cache.CacheKey.USER_INFO_CACHE;

/**
 * @create 2023/12/27 16:46
 * @description 用户基础服务service
 */
@Service
@Slf4j
public class UserServiceImpl implements UserService {

    @Autowired
    private UserMapper userMapper;
    @Resource
    private RedissonClient redisson;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private BusiGroupService busiGroupService;
    @Autowired
    private UserGroupMemberService userGroupMemberService;
    @Autowired
    private BusiGroupMemberService busiGroupMemberService;

    @Override
    public UserPO queryByUserId(Long userId) {
        RBucket<UserPO> userInfoBucket = redisson.getBucket(USER_INFO_CACHE.format(String.valueOf(userId)), JsonJacksonCodec.INSTANCE);
        UserPO userPO = userInfoBucket.get();
        if (userPO != null) {
            return userPO;
        }
        userPO = userMapper.selectById(userId);
        if (userPO != null) {
            userInfoBucket.set(userPO, 30, TimeUnit.MINUTES);
        }
        return userPO;
    }

    @Override
    public UserPO queryByUsername(String username) {
        RBucket<UserPO> userInfoBucket = redisson.getBucket(USER_INFO_CACHE.format(username), JsonJacksonCodec.INSTANCE);
        UserPO userPO = userInfoBucket.get();
        if (userPO != null) {
            return userPO;
        }
        LambdaQueryWrapper<UserPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserPO::getUsername, username);
        queryWrapper.orderByDesc(UserPO::getId);
        queryWrapper.last(" limit 1");
        userPO = userMapper.selectOne(queryWrapper);
        if (userPO != null) {
            userInfoBucket.set(userPO, 30, TimeUnit.MINUTES);
        }
        return userPO;
    }


    @Override
    public List<UserPO> queryByUserIds(Collection<Long> userIdLists) {
        if (CollectionUtils.isEmpty(userIdLists)) {
            return Collections.emptyList();
        }
        String[] bucketNames = userIdLists.stream().map(userId -> USER_INFO_CACHE.format(String.valueOf(userId))).collect(Collectors.toList()).toArray(new String[userIdLists.size()]);
        RBuckets bucket = redisson.getBuckets(JsonJacksonCodec.INSTANCE);
        Map<String, UserPO> userInfoMap = bucket.get(bucketNames);
        if (!CollectionUtils.isEmpty(userInfoMap) && userInfoMap.size() == userIdLists.size()) {
            return userInfoMap.values().stream().collect(Collectors.toList());
        }
        List<UserPO> resultList = new ArrayList<>(userIdLists.size());
        resultList.addAll(userInfoMap.values());
        List<Long> matchCacheUserIdList = userInfoMap.values().stream().map(UserPO::getId).collect(Collectors.toList());
        Set<Long> notMatchCacheUserIdSet = userIdLists.stream().filter(userId -> !matchCacheUserIdList.contains(userId)).collect(Collectors.toSet());
        if (CollectionUtils.isEmpty(notMatchCacheUserIdSet)) {
            return resultList;
        }
        List<UserPO> userPOS = userMapper.selectBatchIds(notMatchCacheUserIdSet);
        RBatch rBatch = redisson.createBatch();
        for (UserPO userPO : userPOS) {
            rBatch.getBucket(USER_INFO_CACHE.format(String.valueOf(userPO.getId())), JsonJacksonCodec.INSTANCE).setAsync(userPO, 1, TimeUnit.MINUTES);
            resultList.add(userPO);
        }
        rBatch.execute();
        return resultList;
    }

    @Override
    public List<UserPO> queryInUserNameList(Collection<String> usernameList) {
        String[] bucketNames = usernameList.stream().map(username -> USER_INFO_CACHE.format(username)).collect(Collectors.toList()).toArray(new String[usernameList.size()]);
        RBuckets bucket = redisson.getBuckets(JsonJacksonCodec.INSTANCE);
        Map<String, UserPO> userInfoMap = bucket.get(bucketNames);
        if (!CollectionUtils.isEmpty(userInfoMap) && userInfoMap.size() == usernameList.size()) {
            return userInfoMap.values().stream().collect(Collectors.toList());
        }

        List<UserPO> resultList = new ArrayList<>(usernameList.size());
        resultList.addAll(userInfoMap.values());
        List<String> matchCacheUsernameList = userInfoMap.values().stream().map(UserPO::getUsername).collect(Collectors.toList());
        Set<String> notMatchCacheUsernameList = usernameList.stream().filter(userId -> !matchCacheUsernameList.contains(userId)).collect(Collectors.toSet());
        if (CollectionUtils.isEmpty(notMatchCacheUsernameList)) {
            return resultList;
        }

        LambdaQueryWrapper<UserPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(UserPO::getUsername, notMatchCacheUsernameList);
        List<UserPO> userPOS = userMapper.selectList(queryWrapper);
        RBatch rBatch = redisson.createBatch();
        for (UserPO userPO : userPOS) {
            //目前夜莺更新用户信息没有及时同步到alerthub，所以缓存设置时间较短
            rBatch.getBucket(USER_INFO_CACHE.format(userPO.getUsername()), JsonJacksonCodec.INSTANCE).setAsync(userPO, 1, TimeUnit.MINUTES);
            resultList.add(userPO);
        }
        rBatch.execute();
        return resultList;
    }


    @Override
    public List<UserPO> queryAllUser() {
        //过滤掉root用户
        List<String> usernameList = JSON.parseObject(apolloApplicationConfig.getFilterN9eUser(), List.class);
        LambdaQueryWrapper<UserPO> queryWrapper = new LambdaQueryWrapper<>();
        if (!CollectionUtils.isEmpty(usernameList)) {
            queryWrapper.notIn(UserPO::getUsername, usernameList);
        }
        return userMapper.selectList(queryWrapper);
    }

    @Override
    public boolean refreshUserCache(Long userId) {
        RBucket<UserPO> userInfoBucket = redisson.getBucket(USER_INFO_CACHE.format(String.valueOf(userId)), JsonJacksonCodec.INSTANCE);
        userInfoBucket.delete();
        log.info("删除用户缓存，userId：{}", userId);
        return true;
    }


    @Override
    public List<UserPO> queryLikeUsername(String username, int limit) {
        //模糊搜索走不了缓存
        LambdaQueryWrapper<UserPO> queryWrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotEmpty(username)) {
            queryWrapper.like(UserPO::getUsername, username);
        }
        queryWrapper.orderByDesc(UserPO::getId);
        queryWrapper.last("limit " + limit);
        return userMapper.selectList(queryWrapper);
    }

    @Override
    public List<UserVO> userListSelection(String username) {
        List<UserPO> userPOS;
        if (StringUtils.isEmpty(username)) {
            userPOS = this.queryForUserSelection();
        } else {
            userPOS = this.queryLikeUsername(username,10);
        }
        return userPOS.stream().map(userPO -> {
            UserVO userVO = BeanConvertUtils.convert(userPO, UserVO.class);
            userVO.setPortrait(userPortraitWrapper(userVO.getPortrait()));
            return userVO;
        }).collect(Collectors.toList());
    }

    @Override
    public List<UserPO> queryForUserSelection() {
        UserPO currentUser = this.queryByUsername(UserUtil.getUsername());
        if (currentUser == null) {
            return Collections.emptyList();
        }
        List<UserGroupMemberPO> userGroupMemberPOS = userGroupMemberService.queryByUserId(currentUser.getId());
        if (CollectionUtils.isEmpty(userGroupMemberPOS)) {
            return Collections.emptyList();
        }
        List<Long> groupIdList = userGroupMemberPOS.stream().map(item -> item.getGroupId()).collect(Collectors.toList());
        List<BusiGroupMemberPO> busiGroupMemberPOS = busiGroupMemberService.queryByUserGroupId(groupIdList);
        if (CollectionUtils.isEmpty(busiGroupMemberPOS)) {
            return Collections.emptyList();
        }
        List<Long> userGroupIdList = busiGroupMemberPOS.stream().map(BusiGroupMemberPO::getUserGroupId).distinct().collect(Collectors.toList());
        //当前自己所在业务组的其他人
        List<UserGroupMemberPO> currentGroupUserGroupMemberList = userGroupMemberService.queryInGroupId(userGroupIdList);
        if (CollectionUtils.isEmpty(currentGroupUserGroupMemberList)) {
            return Collections.emptyList();
        }
        List<Long> myBizGroupUserIdList = currentGroupUserGroupMemberList.stream().map(UserGroupMemberPO::getUserId).collect(Collectors.toList());
        List<UserPO> allGroupUserList = this.queryAllUser();
        List<UserPO> myGroupUserList = new ArrayList<>();
        List<UserPO> otherGroupUserList = new ArrayList<>();
        for (UserPO userPO : allGroupUserList) {
            if(myBizGroupUserIdList.contains(userPO.getId())) {
                myGroupUserList.add(userPO);
            } else {
                otherGroupUserList.add(userPO);
            }
        }
        //优先展示自己组的用户，再展示其他组的人
        myGroupUserList.addAll(otherGroupUserList);
        return myGroupUserList;
    }

    private String userPortraitWrapper(String portraitUrl) {
        return portraitUrl.startsWith("http") ? portraitUrl : apolloApplicationConfig.getDefaultAvatarHostPrefix() + portraitUrl;
    }
}
