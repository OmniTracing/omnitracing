package io.omnitracing.observation.datacollector.web.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.observation.datacollector.dto.PaasInstanceDTO;
import io.omnitracing.observation.datacollector.util.StrUtil;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.util.Date;

/**
 * paas实例表
 *
 * @TableName paas_instance
 */
@TableName(value = "t_paas_instance")
@Data
public class PaasInstancePO implements Serializable {
    /**
     * id
     */
    @TableId(type = IdType.AUTO)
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
     * IP地址
     */
    private String ip;

    /**
     * 端口
     */
    private Integer port;

    /**
     * 类型，MySQL、Redis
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

    /**
     * 删除状态,0未删除,其他删除
     */
    @TableLogic(value = "0", delval = "id")
    private Long deleted;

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

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    public PaasInstanceDTO model2vo() {
        PaasInstanceDTO vo = new PaasInstanceDTO();
        BeanUtils.copyProperties(this, vo);
        // 秘钥脱敏
        vo.setSecretKey(PaasInstancePO.maskKey(vo.getSecretKey()));
        return vo;
    }

    public static String maskKey(String secretKey) {
        if (StringUtils.isBlank(secretKey)) {
            return secretKey;
        }
        return StrUtil.replace(secretKey, 4, secretKey.length() - 4, '*');
    }

}
