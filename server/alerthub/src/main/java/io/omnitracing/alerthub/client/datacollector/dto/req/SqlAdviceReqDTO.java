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
 * @date 2025/11/28
 * @description sql优化建议DTO
 */
@Data
public class SqlAdviceReqDTO implements Serializable {

    /**
     * sql内容
     */
    private String sql;

    /**
     * 实例id
     */
    private String instanceId;

    /**
     * 地域
     */
    private String region;

    /**
     * 数据库名
     */
    private String schema;

}
