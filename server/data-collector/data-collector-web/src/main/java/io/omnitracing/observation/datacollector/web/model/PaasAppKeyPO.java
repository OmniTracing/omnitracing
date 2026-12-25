package io.omnitracing.observation.datacollector.web.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.observation.datacollector.dto.PaasAppKeyDTO;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.util.Date;

/**
 * paas应用密钥表
 * @TableName paas_app_key
 */
@TableName(value ="t_paas_app_key")
@Data
public class PaasAppKeyPO implements Serializable {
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

    /**
     * 删除状态,0未删除,其他删除
     */
    @TableLogic(value = "0", delval = "id")
    private Long deleted;

    /**
     * 腾讯云请求地址
     * 内网域名：internal.tencentcloudapi.com
     * 外网域名：tencentcloudapi.com
     */
    private String endpoint;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;


    public PaasAppKeyDTO model2vo(){
        PaasAppKeyDTO vo = new PaasAppKeyDTO();
        BeanUtils.copyProperties(this, vo);
        // 数据脱敏
        vo.maskData();
        return vo;
    }
}
