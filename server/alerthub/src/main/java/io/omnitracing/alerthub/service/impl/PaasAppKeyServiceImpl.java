package io.omnitracing.alerthub.service.impl;

import io.omnitracing.alerthub.client.datacollector.dto.PageResponseDto;
import io.omnitracing.alerthub.client.datacollector.DataCollectorClient;
import io.omnitracing.alerthub.service.PaasAppKeyService;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.client.datacollector.dto.PaasAppKeyDTO;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasAppKeyAddReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasAppKeyPageReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasAppKeyUpdateReq;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;

/**
 * @create 2024/11/28 20:43
 */
@Service
public class PaasAppKeyServiceImpl implements PaasAppKeyService {

    @Autowired
    private DataCollectorClient dataCollectorClient;

    @Override
    public PaasAppKeyDTO insert(PaasAppKeyAddReq req) {
        req.setCreateBy(UserUtil.getUsername());
        return call("add", () -> dataCollectorClient.addAppKey(req));
    }

    @Override
    public PaasAppKeyDTO update(PaasAppKeyUpdateReq req) {
        req.setUpdateBy(UserUtil.getUsername());
        return call("update", () -> dataCollectorClient.updateAppKey(req));
    }

    @Override
    public boolean delete(Long id) {
        String operator = UserUtil.getUsername();
        return call("delete", () -> dataCollectorClient.deleteAppKey(id, operator));
    }

    @Override
    public PageResponseDto<PaasAppKeyDTO> page(PaasAppKeyPageReq req) {
        return call("page", () -> dataCollectorClient.pageAppKey(req));
    }

    /** Translates a data-collector transport/business failure into the runtime exception callers expect. */
    private <T> T call(String op, Call<T> call) {
        try {
            return call.run();
        } catch (IOException e) {
            throw new RuntimeException("data-collector paasAppKey." + op + " failed", e);
        }
    }

    private interface Call<T> {
        T run() throws IOException;
    }
}
