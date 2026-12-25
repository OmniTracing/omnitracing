package io.omnitracing.alerthub.web.controller.req;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;

import java.io.Serializable;

/**
 * 审计记录请求
 * @create 2024/1/12 16:55
 */
@Data
public class OperateAuditReq extends PageQuery implements Serializable {

    /**
     * 是否升序
     */
    private boolean asc;

    /**
     * 告警ID
     */
    private String incidentid;

    /**
     * 关联ID
     */
    private String refId;

    /**
     * 记录类型
     */
    private String types;


    public LambdaQueryWrapper<HubOperateAuditPO> queryWrappers() {
        LambdaQueryWrapper<HubOperateAuditPO> lambdaQueryWrapper = Wrappers.lambdaQuery(new HubOperateAuditPO());
        lambdaQueryWrapper.eq(StringUtils.isNotBlank(this.getIncidentid()), HubOperateAuditPO::getRefId, this.getIncidentid());
        lambdaQueryWrapper.eq(StringUtils.isNotBlank(this.getRefId()), HubOperateAuditPO::getRefId, this.getRefId());
        lambdaQueryWrapper.eq(StringUtils.isNotBlank(this.getTypes()), HubOperateAuditPO::getType, this.getTypes());
        lambdaQueryWrapper.eq(HubOperateAuditPO::getDeleted, "n");
        lambdaQueryWrapper.orderBy(true, asc, HubOperateAuditPO::getId);
        return lambdaQueryWrapper;
    }

    public Page<HubOperateAuditPO> getPage() {
        return new Page<>(this.getPageNo(), this.getPageSize(), true);
    }

}
