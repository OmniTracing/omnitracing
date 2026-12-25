package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

/**
 * @create 2024/2/26 16:19
 * @description 告警指标数据,给大盘使用
 */
@Data
public class AlertIndicatorRespVO {

    private Integer id;
    private String name;
    private String value;
}
