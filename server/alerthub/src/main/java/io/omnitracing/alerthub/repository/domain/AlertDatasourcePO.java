package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.alerthub.web.controller.resp.IntegrationDatasourceVO;
import lombok.Data;
import org.springframework.beans.BeanUtils;

/**
 * 告警集成类型
 * @TableName hub_alert_datasource
 */
@TableName(value ="hub_alert_datasource")
@Data
public class AlertDatasourcePO extends BaseEntity {
    /**
     * 
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 名字
     */
    private String name;

    /**
     * 类型
     */
    private String type;

    /**
     * icon url
     */
    private String icon;

    /**
     * 说明文档
     */
    private String doc;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    /**
     * po转vo
     * @return
     */
    public IntegrationDatasourceVO po2vo(){
        IntegrationDatasourceVO vo = new IntegrationDatasourceVO();
        BeanUtils.copyProperties(this, vo);
        return vo;
    }
}
