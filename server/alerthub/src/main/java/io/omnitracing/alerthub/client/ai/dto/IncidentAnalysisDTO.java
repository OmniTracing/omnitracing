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
package io.omnitracing.alerthub.client.ai.dto;

import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Kafka message published when an incident is triggered; consumed by observation-ai.
 *
 * <p>Wire contract shared with observation-ai; field names must stay identical to
 * {@code io.omnitracing.observation.ai.facade.dto} because both sides bind by JSON name.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentAnalysisDTO {
    private String incidentId;
    private String description;
    private String title;
    private Map<String, String> labels;
    private Long groupId;
    private String groupName;
    private Long eventTime;
    private String severity;
}
