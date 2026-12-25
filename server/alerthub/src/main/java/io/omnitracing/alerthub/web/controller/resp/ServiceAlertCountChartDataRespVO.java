package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/3/15 16:28
 * @description
 */
@Data
public class ServiceAlertCountChartDataRespVO {

    /**
     * 服务名
     */
    private List<String> serviceNameList;

    /**
     * info级别告警数量list
     */
    private List<Integer> infoCountList;

    /**
     * warning级别告警数量list
     */
    private List<Integer> warningCountList;

    /**
     * critical级别告警数量list
     */
    private List<Integer> criticalCountList;

}
