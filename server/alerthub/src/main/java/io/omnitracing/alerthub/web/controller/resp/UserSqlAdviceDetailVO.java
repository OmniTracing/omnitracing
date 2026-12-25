package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

/**
 * @date 2025/12/10
 * @description sql优化建议VO
 */
@Data
public class UserSqlAdviceDetailVO {

    /**
     * 建议类型名
     */
    private String name;

    /**
     * 建议内容
     */
    private String advice;
}
