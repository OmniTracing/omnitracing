package io.omnitracing.observation.datacollector.dto.req;

import io.omnitracing.observation.datacollector.enums.PaasTypeEnum;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * @create 2024/12/20 10:46
 */
@Data
public class TencentInstancePageReq extends PageQuery implements Serializable {

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 区域
     */
    private String region;

    /**
     * 类型，MySQL、Redis
     *
     * @see PaasTypeEnum
     */
    private String type;

    /**
     * 环境
     */
    private String env;

    /**
     * ip
     */
    private String ip;

    /**
     * 实例 ID
     */
    private List<String> instanceIds;

    /**
     * 应用ID
     */
    private String secretId;

    /**
     * 密钥
     */
    private String secretKey;

}
