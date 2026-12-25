package io.omnitracing.observation.datacollector.dto;

import io.omnitracing.observation.datacollector.util.StrUtil;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * @create 2024/11/28 17:41
 */
@Data
public class PaasAppKeyDTO implements Serializable {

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
     * 应用ID
     */
    private String secretId;

    /**
     * 密钥
     */
    private String secretKey;

    /**
     * enabled:启用，disabled:禁用
     */
    private String status;

    /**
     * 创建人
     */
    private String createBy;

    /**
     * 更新人
     */
    private String updateBy;

    /**
     * 创建时间
     */
    private Date createAt;

    /**
     * 更新时间
     */
    private Date updateAt;

    public void maskData() {
        this.setSecretKey(StrUtil.replace(secretKey, 4, secretKey.length() - 4, '*'));
    }
}
