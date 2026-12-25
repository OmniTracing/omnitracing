/*
 * Copyright 2026 The OmniTracing Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.omnitracing.alerthub.client.datacollector.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * @create 2025/3/4 17:33
 */
@Data
public class PaasMetricDTO implements Serializable {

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
     * 额外维度配置，JSON格式
     * 例：[{"name":"pod_name","valueTemplate":"${instanceId}-etcd-0"}]
     */
    private String extraDimensions;

}
