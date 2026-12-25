package io.omnitracing.alerthub.web.controller.resp;

import io.omnitracing.alerthub.client.datacollector.dto.PaasMetricDTO;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * @create 2025/3/5 19:17
 */
@Data
@Accessors(chain = true)
public class PaasMetricMapDTO {


    /**
     * paas类型
     */
    private String paasType;


    /**
     * 当前paas下面的指标
     */
    private List<PaasMetricMap> metricMapList;


    @Data
    @Accessors(chain = true)
    public static class PaasMetricMap {

        /**
         * 指标分类
         */
        private String metricType;

        /**
         * 指标列表
         */
        private List<PaasMetricDTO> metricList;
    }

}
