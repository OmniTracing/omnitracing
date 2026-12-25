package io.omnitracing.alerthub.common.bo.resp;

import lombok.Data;

/**
 * @date 2025/2/25
 * @description
 */
@Data
public class HisIncidentRespondersDataRespBO {

    //平均值
    private double avgVal;

    //最大值
    private double maxVal;

    //用户名
    private String username;
}
