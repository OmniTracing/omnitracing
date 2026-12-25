package io.omnitracing.observation.datacollector.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 额外维度配置
 * 用于配置指标除主维度外额外需要的维度信息
 */
@Data
public class ExtraDimensionConfig implements Serializable {

    /**
     * 维度名称，如：pod_name、topicId、broker_ip等
     */
    private String name;

    /**
     * 维度值模板，支持占位符替换
     * 支持的占位符：${instanceId}、${name}、${region}、${ip}、${port}、${type}、${env}、${teamGroup}、${groupId}
     * 以及extraData(JSON)中的自定义字段
     * 例：${instanceId}-etcd-0、${region}-${instanceId}、${customField}
     */
    private String valueTemplate;

}
