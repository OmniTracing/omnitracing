package io.omnitracing.alerthub.common.bo.resp;

import lombok.Data;

import java.util.Objects;

/**
 * @create 2024/1/25 20:20
 * @description
 */
@Data
public class AlertHubIncidentEsItemRespBO {

    private String key;

    private Object val;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AlertHubIncidentEsItemRespBO that = (AlertHubIncidentEsItemRespBO) o;
        return Objects.equals(key, that.key) && Objects.equals(val, that.val);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key, val);
    }

}
