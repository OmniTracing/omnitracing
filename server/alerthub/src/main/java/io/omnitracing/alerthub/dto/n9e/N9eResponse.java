package io.omnitracing.alerthub.dto.n9e;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @create 2024/7/3 20:27
 */
@Data
public class N9eResponse<T> {

    @JsonProperty("err")
    private String err;

    @JsonProperty("dat")
    private T dat;
}
