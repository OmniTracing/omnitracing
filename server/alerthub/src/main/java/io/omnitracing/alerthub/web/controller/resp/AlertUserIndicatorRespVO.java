package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

/**
 * @create 2024/2/26 16:20
 * @description
 */
@Data
public class AlertUserIndicatorRespVO {

    private String username;
    private String mttaAvg;
    private String mttaMax;
    private String mttrAvg;
    private String mttrMax;

    //p50和p90历史老字段，预计后续会下线
    /**
     * @deprecated
     */
    private String mttaP50;
    /**
     * @deprecated
     */
    private String mttaP90;
    /**
     * @deprecated
     */
    private String mttrP50;
    /**
     * @deprecated
     */
    private String mttrP90;

    //告警总数
    private Integer alertCount;
    //告警出来没有处理的总数
    private Integer alertNotAckCount;
}
