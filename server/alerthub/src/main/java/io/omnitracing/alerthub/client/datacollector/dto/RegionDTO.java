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
 * 地域信息
 * @create 2024/12/9 19:42
 */
@Data
public class RegionDTO implements Serializable {

    /**
     * 地域id
     */
    private String region;

    /**
     * 地域名称
     */
    private String name;

    /**
     * 地域id
     */
    private Integer regionId;
}
