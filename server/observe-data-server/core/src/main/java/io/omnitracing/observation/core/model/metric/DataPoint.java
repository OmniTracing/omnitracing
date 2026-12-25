package io.omnitracing.observation.core.model.metric;

import lombok.Data;

/**
 * @create 2025/10/13 15:33
 * @description TODO
 */
@Data
public class DataPoint {

    Long timestamp;

    Double value;
}
