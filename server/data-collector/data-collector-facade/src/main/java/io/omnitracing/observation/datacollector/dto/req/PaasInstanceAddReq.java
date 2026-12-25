package io.omnitracing.observation.datacollector.dto.req;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 新增腾讯云实例
 *
 * @create 2024/11/28 17:15
 */
@Data
public class PaasInstanceAddReq implements Serializable {

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 实例ID
     */
    private List<InstanceInfo> instances;

    /**
     * 环境
     */
    private String env;

    /**
     * 团队组
     */
    private String teamGroup;

    /**
     * 类型，MySQL、Redis
     */
    private String type;

    /**
     * 创建人
     */
    private String createBy;

    /**
     * 应用ID
     */
    private String secretId;

    /**
     * 密钥
     */
    private String secretKey;

    /**
     * 可用区
     */
    private String region;


    @Data
    public static class InstanceInfo implements Serializable {

        /**
         * 实例ID
         */
        private String instanceId;

        /**
         * 关联服务列表
         */
        private List<String> services;
    }

}
