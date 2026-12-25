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
package io.omnitracing.alerthub.client.datacollector.dto.req;

import lombok.Data;

import java.io.Serializable;

/**
 * @create 2024/11/28 17:25
 */
@Data
public class PaasInstancePageReq extends PageQuery implements Serializable {

    /**
     * group ID
     */
    private Long groupId;

    /**
     * 名称
     */
    private String name;

    /**
     * 实例ID
     */
    private String instanceId;

    /**
     * 区域
     */
    private String region;

    /**
     * IP地址
     */
    private String ip;

    /**
     * 端口
     */
    private Integer port;

    /**
     * 类型，MySQL、Redis
     */
    private String type;

    /**
     * 状态
     *
     */
    private String status;

    /**
     * 环境
     */
    private String env;

    /**
     * 团队组
     */
    private String teamGroup;

}
