package io.omnitracing.observation.datacollector.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * @create 2024/12/20 11:03
 */
@Data
@Accessors(chain = true)
public class TencentPaasInstanceDTO implements Serializable {

    /**
     * 实例id
     */
    private String instanceId;

    /**
     * 实例名称
     */
    private String instanceName;

    /**
     * 实例所属可用区
     */
    private String region;

    /**
     * 可用区中文名
     */
    private String regionCname;

    /**
     * ip
     */
    private String ip;

    /**
     * 端口
     */
    private Integer port;

    /**
     * 状态
     */
    private Integer status;

    /**
     * 状态描述
     */
    private String statusDesc;


    /**
     * 是否已经被选中了
     */
    private boolean isSelected;

    /**
     * 额外数据，JSON格式
     */
    private String extraData;

}
