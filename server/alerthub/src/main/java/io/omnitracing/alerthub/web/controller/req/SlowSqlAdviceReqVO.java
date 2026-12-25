package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

/**
 * @date 2025/12/9
 * @description sql优化建议请求VO
 */
@Data
public class SlowSqlAdviceReqVO {

    /**
     * sql语句
     */
    private String sql;

    /**
     * 数据库实例id
     */
    private String dbInstanceId;

    /**
     * 地域
     */
    private String region;

    /**
     * 数据库名
     */
    private String schema;
}
