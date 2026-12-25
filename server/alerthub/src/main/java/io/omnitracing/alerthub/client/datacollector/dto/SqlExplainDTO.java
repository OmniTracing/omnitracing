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
import java.util.List;

/**
 * sql explain 前后变化（alerthub 本地副本；原类用 fastjson @JSONField 解析腾讯云原始字段，
 * data-collector 侧已解析完成，经 HTTP 传过来的是 Jackson 序列化后的 camelCase 字段名）。
 */
@Data
public class SqlExplainDTO implements Serializable {

    private List<SqlExplainDetailDTO> before;

    private List<SqlExplainDetailDTO> after;
}
