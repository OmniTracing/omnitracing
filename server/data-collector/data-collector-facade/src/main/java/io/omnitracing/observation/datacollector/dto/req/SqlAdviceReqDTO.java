package io.omnitracing.observation.datacollector.dto.req;

import lombok.Data;

import java.io.Serializable;

/**
 * @date 2025/11/28
 * @description sql优化建议DTO
 */
@Data
public class SqlAdviceReqDTO implements Serializable {

    /**
     * sql内容
     */
    private String sql;

    /**
     * 实例id
     */
    private String instanceId;

    /**
     * 地域
     */
    private String region;

    /**
     * 数据库名
     */
    private String schema;

}
