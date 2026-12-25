package io.omnitracing.observation.datacollector.web.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.observation.datacollector.dto.PaasMetricDTO;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.util.Date;

/**
 * paas指标表
 * @TableName paas_metric
 */
@TableName(value ="t_paas_metric")
@Data
// TODO
public class PaasMetricPO implements Serializable {
    /**
     * id
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 指标使用类型，job拉取、调用图使用
     */
    private String usageType;

    /**
     * 类型，自定义的，Mysql、Redis
     */
    private String paasType;

    /**
     * 命名空间，腾讯云定义的,如：QCE/CDB
     */
    private String namespace;

    /**
     * 指标英文名
     */
    private String metricName;

    /**
     * 指标中文名
     */
    private String metricCname;

    /**
     * 单位
     */
    private String unit;

    /**
     * 统计周期，单位秒
     */
    private Long period;

    /**
     * 数据类型，sum、max、min、avg、last
     */
    private String statType;

    /**
     * enabled:启用，disabled:禁用
     */
    private String status;

    /**
     * 指标类别
     */
    private String category;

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
     * 额外维度配置，JSON格式
     * 例：[{"name":"pod_name","valueTemplate":"${instanceId}-etcd-0"}]
     * 用于配置该指标除主维度外额外需要的维度信息
     */
    private String extraDimensions;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    public PaasMetricDTO model2vo(){
        PaasMetricDTO vo = new PaasMetricDTO();
        BeanUtils.copyProperties(this, vo);
        return vo;
    }
}
