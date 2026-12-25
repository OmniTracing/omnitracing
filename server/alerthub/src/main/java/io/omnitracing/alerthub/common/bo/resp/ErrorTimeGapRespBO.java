package io.omnitracing.alerthub.common.bo.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @create 2024/2/29 10:50
 * @description 故障的发生和结束时间
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ErrorTimeGapRespBO {

    private long startTime;

    private long closeTime;
}
