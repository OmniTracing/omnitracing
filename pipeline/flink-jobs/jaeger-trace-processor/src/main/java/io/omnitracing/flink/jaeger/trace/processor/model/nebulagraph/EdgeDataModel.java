package io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph;

import lombok.Data;

import java.util.Objects;

/**
 * @create 2024/11/11 17:04
 * @description
 */
@Data
public class EdgeDataModel {

    private String startVid;

    private String endVid;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EdgeDataModel that = (EdgeDataModel) o;
        return Objects.equals(startVid, that.startVid) && Objects.equals(endVid, that.endVid);
    }

    @Override
    public int hashCode() {
        return Objects.hash(startVid, endVid);
    }
}
