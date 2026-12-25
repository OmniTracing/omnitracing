package io.omnitracing.alerthub.common.bo.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @create 2024/2/26 15:55
 * @description 告警指标数据,给大盘使用
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AlertIndicatorRespBO {

    private Integer id;
    private String name;
    private String value;
}
