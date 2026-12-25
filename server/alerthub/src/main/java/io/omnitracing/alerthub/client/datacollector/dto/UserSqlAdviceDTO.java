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
 * @date 2025/12/9
 * @description sql优化建议DTO
 */
@Data
public class UserSqlAdviceDTO implements Serializable {

    //优化建议详情
    private List<SqlAdviceDetailDTO> sqlAdviceDetailDTOs;
    //explain信息
    private SqlExplainDTO sqlExplainDTO;
    private String Comments;
    private String SqlText;
    private String Schema;
    private String Tables;
    private SqlCostDTO Cost;
    private String RequestId;
}
