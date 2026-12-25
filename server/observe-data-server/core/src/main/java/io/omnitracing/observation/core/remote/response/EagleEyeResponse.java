package io.omnitracing.observation.core.remote.response;

import io.omnitracing.observation.core.utils.feign.DecoderResponse;
import lombok.Data;
import org.apache.logging.log4j.util.Strings;

/**
 * @create 2025/10/17 17:20
 * @description TODO
 */
@Data
public class EagleEyeResponse<T> implements DecoderResponse {

    private T dat;

    private String err;

    @Override
    public boolean isSuccess() {
        return Strings.isEmpty(err);
    }

    @Override
    public T getData() {
        return dat;
    }

    @Override
    public String getMessage(){
        return err;
    }
}
