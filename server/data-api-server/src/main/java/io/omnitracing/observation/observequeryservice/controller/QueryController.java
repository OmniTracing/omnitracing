package io.omnitracing.observation.observequeryservice.controller;

import io.omnitracing.observation.observequeryservice.model.ApiResponse;
import io.omnitracing.observation.observequeryservice.model.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/query")
public class QueryController {

    @GetMapping({"/whoami", "/demo"})
    public ApiResponse<Map<String, Object>> whoami(@RequestParam(value = "keyword", required = false) String keyword) {
        UserContext currentUser = UserContext.getCurrentUser();
        Map<String, Object> result = new HashMap<>();
        result.put("caller", currentUser.getCaller());
        result.put("userName", String.valueOf(currentUser.getUserName()));
        result.put("time", LocalDateTime.now().toString());
        if (keyword != null) {
            result.put("keyword", keyword);
        }
        return ApiResponse.success(result);
    }
}
