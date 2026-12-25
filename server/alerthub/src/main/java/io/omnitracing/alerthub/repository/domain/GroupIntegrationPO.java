package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.alerthub.common.enums.ConfigStatusEnum;
import io.omnitracing.alerthub.web.controller.resp.AlertIntegrationConfigVO;
import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.beans.BeanUtils;

@Data
@TableName("hub_group_integration")
@Accessors(chain = true)
public class GroupIntegrationPO extends BaseEntity {

    /**
     * 集成类型 (grafana, prometheus, cms, zabbix, webhook..)
     */
    private String datasourceType;

    /**
     * 归属业务组 id
     */
    private Long groupId;

    /**
     * 集成名称
     */
    private String integrationName;

    /**
     * 集成key，自动生成
     */
    private String integrationKey;

    /**
     * 状态
     * @see ConfigStatusEnum
     */
    private String status;

    /**
     * po 转 vo
     * @return
     */
    public AlertIntegrationConfigVO po2vo(){
        AlertIntegrationConfigVO vo = new AlertIntegrationConfigVO();
        BeanUtils.copyProperties(this, vo);
        return vo;
    }
}
