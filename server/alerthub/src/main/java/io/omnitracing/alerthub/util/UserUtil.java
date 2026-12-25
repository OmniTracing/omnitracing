package io.omnitracing.alerthub.util;

import io.omnitracing.alerthub.common.bo.req.CommonRequestBO;
import io.omnitracing.alerthub.common.enums.WebRequestContextEnum;
import io.omnitracing.alerthub.config.interceptor.WebRequestContext;
import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.service.UserService;
import io.omnitracing.alerthub.web.controller.req.UserInfoVO;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * @create 2024/1/15 14:52
 * @description
 */
@Component
public class UserUtil implements InitializingBean{

    private static UserService userService;
    @Autowired
    private ApplicationContext applicationContext;

    public static final String SYSTEM = "System";

    public static Long getUserId() {
        String username = getUsername();
        if (StringUtils.isBlank(username)) {
            return null;
        }
        UserPO userPO = userService.queryByUsername(username);
        if (userPO == null) {
            return null;
        }
        return userPO.getId();
    }

    public static UserInfoVO getUser() {
        Object commonRequest = WebRequestContext.get(WebRequestContextEnum.COMMON_REQUEST);
        if (commonRequest == null) {
            return null;
        }
        CommonRequestBO commonRequestBO = (CommonRequestBO) commonRequest;
        return commonRequestBO.getUserInfoVO();
    }

    public static Integer getProjectId() {
        UserInfoVO userInfoVO = getUser();
        if (userInfoVO == null) {
            return null;
        }
        return userInfoVO.getProjectId();
    }

    public static String getUsername() {
        UserInfoVO userInfoVO = getUser();
        if (userInfoVO == null) {
            return null;
        }
        return userInfoVO.getLoginName();
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        userService = applicationContext.getBean(UserService.class);
    }
}
