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
 * @create 2024/11/28 17:37
 */
@Data
public class PaasAppKeyUpdateReq implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * 名称
     */
    private String name;

    /**
     * 应用ID
     */
    private String secretId;

    /**
     * 密钥
     */
    private String secretKey;

    /**
     * enabled:启用，disabled:禁用
     */
    private String status;

    /**
     * 更新人
     */
    private String updateBy;

    /**
     * 腾讯云请求地址
     * 内网域名：internal.tencentcloudapi.com
     * 外网域名：tencentcloudapi.com
     */
    private String endpoint;


}
