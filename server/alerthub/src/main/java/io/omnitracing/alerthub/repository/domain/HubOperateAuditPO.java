package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.web.controller.resp.OperateAuditVO;
import io.omnitracing.alerthub.util.JsonUtils;
import lombok.Data;
import lombok.experimental.Accessors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.util.Date;

/**
 * 操作记录表
 *
 * @TableName hub_operate_audit
 */
@TableName(value = "hub_operate_audit")
@Data
@Accessors(chain = true)
public class HubOperateAuditPO implements Serializable {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 操作人员 id
     */
    private String creatorId;

    /**
     * 关联人员 id
     */
    private String accountId;

    /**
     * 关联资源 id
     */
    private String refId;

    /**
     * 操作类型 (通知: i_notify)
     *
     * @see OperateAuditTypeEnum
     */
    private String type;

    /**
     * 操作详情, 不同的类型对应的结构不同
     *
     * @see OperateAuditTypeEnum
     */
    private String detail;

    /**
     * 创建时间
     */
    private Date createAt;

    /**
     * 更新时间
     */
    private Date updateAt;

    /**
     * 更新人
     */
    private String updateBy;

    /**
     * 删除标志
     */
    private String deleted;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    /**
     * po转vo
     * @return
     */
    public OperateAuditVO po2Vo() {
        OperateAuditVO operateAuditVO = new OperateAuditVO();
        BeanUtils.copyProperties(this, operateAuditVO);
        String detailJson = this.getDetail();
        if (StringUtils.isNotBlank(detailJson) && !"{}".equals(detailJson)) {
            OperateAuditTypeEnum auditTypeEnum = OperateAuditTypeEnum.getByCode(this.getType());
            if (auditTypeEnum != null) {
                operateAuditVO.setDetail(JsonUtils.toObject(detailJson, auditTypeEnum.getClassName()));
            }
        }
        return operateAuditVO;
    }

}
