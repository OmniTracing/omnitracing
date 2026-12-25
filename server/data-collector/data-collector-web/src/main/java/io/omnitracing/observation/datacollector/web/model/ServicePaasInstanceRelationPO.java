package io.omnitracing.observation.datacollector.web.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;

import io.omnitracing.observation.datacollector.dto.RelationSvrPaasDTO;
import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.beans.BeanUtils;

/**
 * 服务跟paas实例关联表
 * @TableName service_paas_instance_relation
 */
@TableName(value ="t_service_paas_instance_relation")
@Data
@Accessors(chain = true)
public class ServicePaasInstanceRelationPO implements Serializable {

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
    private String serviceName;

    /**
     * 实例ID
     */
    private String instanceId;

    /**
     * 环境类型，uat、prod
     */
    private String env;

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

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    public RelationSvrPaasDTO model2vo(){
        RelationSvrPaasDTO vo = new RelationSvrPaasDTO();
        BeanUtils.copyProperties(this, vo);
        return vo;
    }
}
