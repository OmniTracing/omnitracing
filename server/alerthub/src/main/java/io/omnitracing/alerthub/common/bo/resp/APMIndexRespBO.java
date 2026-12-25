package io.omnitracing.alerthub.common.bo.resp;

import com.alibaba.fastjson.annotation.JSONField;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import lombok.Data;
import org.apache.commons.collections4.CollectionUtils;

import java.io.Serializable;
import java.util.List;

/**
 * @date 2023/9/5 20:15
 * @Description
 */

@Data
public class APMIndexRespBO implements Serializable {
    private String status;
    private String isPartial;

    private Data data;

    @lombok.Data
    public static class Data implements Serializable {
        private String resultType;

        private List<Result> result;
    }

    @lombok.Data
    public static class Result implements Serializable {
        private Metric metric;

        private Object[] value;

        private List<Object[]> values;
    }

    @lombok.Data
    public static class Metric implements Serializable {
        private String httpMethod;
        private String httpRoute;
        private String serviceName;
        @JSONField(name = "interface")
        private String dubboInterface;
        @JSONField(name = "method")
        private String dubboMethod;
    }

    public boolean isSuccess() {
        return AlertDispatcherConstants.SUCCESS.equalsIgnoreCase(this.getStatus()) && CollectionUtils.isNotEmpty(this.getData().getResult());
    }

}
