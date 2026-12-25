package io.omnitracing.observation.core.storage.log.model;


public class DataPoint {

    private Object[] datapoint = new Object[2];

    private long timestamp;
    private String value;

    public DataPoint(long timestamp, String value) {
        this.datapoint[0] = timestamp;
        this.datapoint[1] = value;

        this.timestamp = timestamp;
        this.value = value;
    }


}
