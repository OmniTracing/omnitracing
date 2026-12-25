package io.omnitracing.alerthub.common.bo.req;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.omnitracing.alerthub.repository.domain.HubAlertDispatchRelationPO;
import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
import io.omnitracing.alerthub.web.controller.req.PageQuery;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * @create 2024/2/28 17:45
 * @description 服务名称分页查询BO
 */
@Data
public class ServiceNamePageQueryBO extends PageQuery implements Serializable {

    private List<Long> groupIdList;

    private Integer pageNo;

    private Integer pageSize;

    public Page<HubAlertDispatchRelationPO> getPage() {
        return new Page<>(this.getPageNo(), this.getPageSize(), true);
    }
}
