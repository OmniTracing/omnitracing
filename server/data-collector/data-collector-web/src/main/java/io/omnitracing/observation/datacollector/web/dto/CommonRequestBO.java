package io.omnitracing.observation.datacollector.web.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @create 2024/1/15 15:12
 * @description
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CommonRequestBO {

    private String traceId;
}
