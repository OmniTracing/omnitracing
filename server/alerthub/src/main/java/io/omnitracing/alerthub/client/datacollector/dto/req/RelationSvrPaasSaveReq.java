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
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.List;

/**
 * @create 2025/2/27 15:54
 */
@Data
@Accessors(chain = true)
public class RelationSvrPaasSaveReq implements Serializable {

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 服务列表
     */
    private List<String> services;

    /**
     * 实例ID
     */
    private String instanceId;

    /**
     * 环境
     */
    private String env;

    /**
     * 创建人
     */
    private String createBy;

}
