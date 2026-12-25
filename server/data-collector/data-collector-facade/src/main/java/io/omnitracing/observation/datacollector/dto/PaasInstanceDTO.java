package io.omnitracing.observation.datacollector.dto;

import io.omnitracing.observation.datacollector.enums.PaasTypeEnum;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * @create 2024/11/28 17:30
 */
@Data
public class PaasInstanceDTO implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 名称
     */
    private String name;

    /**
     * 实例ID
     */
    private String instanceId;

    /**
     * 区域
     */
    private String region;

    /**
     * 可用区中文名
     */
    private String regionCname;

    /**
     * IP地址
     */
    private String ip;

    /**
     * 端口
     */
    private Integer port;

    /**
     * 类型，MySQL、Redis
     * @see PaasTypeEnum#getCode()
     */
    private String type;

    /**
     * enabled:启用，disabled:禁用
     */
    private String status;

    /**
     * 环境类型，uat、prod
     */
    private String env;

    /**
     * 团队组
     */
    private String teamGroup;

    /**
     * 腾讯云地址
     * // TODO
     */
    private String tencentCloudUrl;

    /**
     * 服务列表
     */
    private List<String> serviceList;

    /**
     * 密钥状态
     * enabled:启用，disabled:禁用
     * // TODO
     */
    private String secretStatus;

    /**
     * 应用ID
     */
    private String secretId;

    /**
     * 密钥
     */
    private String secretKey;

    /**
     * 额外数据，JSON格式
     */
    private String extraData;

}
