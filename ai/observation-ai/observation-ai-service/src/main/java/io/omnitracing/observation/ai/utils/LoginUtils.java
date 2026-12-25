package io.omnitracing.observation.ai.utils;

import io.omnitracing.observation.ai.vo.resp.UserInfo;
import org.apache.commons.lang3.StringUtils;

/**
 * Created by charles on 2021/2/4.
 */
public class LoginUtils {

    private LoginUtils() {

    }

    /**
     * 当前登录用户
     */
    private static ThreadLocal<UserInfo> LOGIN_USER_INFO = new ThreadLocal<>();

    /**
     * 获取当前登录用户
     *
     * @return
     */
    public static UserInfo getStaffInfo() {
        return LOGIN_USER_INFO.get();
    }

    /**
     * 获取当前登录用户名称
     *
     * @return
     */
    public static String getStaffName() {
        UserInfo loginUserInfo = LOGIN_USER_INFO.get();
        if (loginUserInfo != null) {
            return loginUserInfo.getLoginName();
        }
        return StringUtils.EMPTY;
    }

    /**
     * 获取当前登录用户中文名称
     *
     * @return
     */
    public static String getStaffNameCn() {
        UserInfo loginUserInfo = LOGIN_USER_INFO.get();
        if (loginUserInfo != null) {
            return loginUserInfo.getChineseName();
        }
        return StringUtils.EMPTY;
    }

    /**
     * 设置当前登录用户
     *
     * @param userInfo
     */
    public static void setLoginUser(UserInfo userInfo) {
        LOGIN_USER_INFO.set(userInfo);
    }

    /**
     * 清除当前登录用户
     */
    public static void clear() {
        LOGIN_USER_INFO.remove();
    }
}

