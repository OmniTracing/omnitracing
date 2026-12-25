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

import io.omnitracing.alerthub.client.datacollector.enums.PaasTypeEnum;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * @create 2024/12/20 10:46
 */
@Data
public class TencentInstancePageReq extends PageQuery implements Serializable {

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 区域
     */
    private String region;

    /**
     * 类型，MySQL、Redis
     *
     * @see PaasTypeEnum
     */
    private String type;

    /**
     * 环境
     */
    private String env;

    /**
     * ip
     */
    private String ip;

    /**
     * 实例 ID
     */
    private List<String> instanceIds;

    /**
     * 应用ID
     */
    private String secretId;

    /**
     * 密钥
     */
    private String secretKey;

}
