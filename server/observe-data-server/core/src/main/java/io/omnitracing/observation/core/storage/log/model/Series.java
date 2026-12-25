package io.omnitracing.observation.core.storage.log.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * {
 *         "metric": {
 *           "__name__": "count(*)",
 *           "level": "info"
 *         },
 *         "values": [
 *           [
 *             1704067200,
 *             "103125"
 *           ],
 *           [
 *             1704088800,
 *             "102500"
 *           ],
 *           [
 *             1704110400,
 *             "103125"
 *           ],
 *           [
 *             1704132000,
 *             "102500"
 *           ]
 *         ]
 *       }
 */
public class Series implements Serializable {

    public static final String __NAME__ = "__name__";

    private Map<String, String> metric;

    private Object[] value;

    public Series() {}

    public Series(Map<String, String> metric, Object[] value) {
        this.setMetric(metric);
        this.setValue(value);
    }

    public Map<String, String> getMetric() {
        return metric;
    }

    public void setMetric(Map<String, String> metric) {
        this.metric = metric;
    }

    public Object[] getValue() {
        return value;
    }

    public void setValue(Object[] data) {
        this.value = data;
        if (this.value != null && this.value.length > 0) {
            // timestamp format to second
            this.value[0] = Double.valueOf(this.value[0].toString()).longValue();
        }
    }

}
