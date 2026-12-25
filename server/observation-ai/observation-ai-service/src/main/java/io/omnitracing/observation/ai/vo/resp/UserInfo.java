package io.omnitracing.observation.ai.vo.resp;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

/**
 * @date 2026/7/7
 * @description
 */
@Data
public class UserInfo {

    /**
     * 员工名称(英文)
     */
    @JsonAlias("LoginName")
    private String loginName;

    /**
     * 员工名称(中文)
     */
    @JsonAlias("ChineseName")
    private String chineseName;
}
