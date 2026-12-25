package io.omnitracing.alerthub.web.controller;


import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.service.UserService;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.resp.UserVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * @create 2023/12/27 19:40
 * @description
 */
@RestController
@RequestMapping("/user")
@Slf4j
public class UserController {

    @Autowired
    private UserService userService;

    @GetMapping("/userListSelection")
    public BaseResponse<List<UserVO>> userListSelection(String username) {
        return ApiRequestSession.createResponse(id-> BaseResponse.build(userService.userListSelection(username)));
    }

    @GetMapping("/queryUserInfo")
    public BaseResponse<List<UserPO>> queryUserInfo(String ids) {
        String[] idsArr = ids.split(",");
        List<Long> userIdList = new ArrayList<>();
        for (String userIdStr : idsArr) {
            userIdList.add(Long.valueOf(userIdStr));
        }
        return BaseResponse.build(userService.queryByUserIds(userIdList));
    }

}
