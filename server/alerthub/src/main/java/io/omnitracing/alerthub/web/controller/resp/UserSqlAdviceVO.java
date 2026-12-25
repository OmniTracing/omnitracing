package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

import java.util.List;

/**
 * @date 2025/12/10
 * @description
 */
@Data
public class UserSqlAdviceVO {

    /**
     * sql优化建议
     */
    private List<UserSqlAdviceDetailVO> userSqlAdviceDetailList;
}
