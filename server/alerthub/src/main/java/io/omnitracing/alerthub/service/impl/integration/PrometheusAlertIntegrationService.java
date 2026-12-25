package io.omnitracing.alerthub.service.impl.integration;

import io.omnitracing.alerthub.DatasourceEnum;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.service.AlertIntegrationService;
import io.omnitracing.alerthub.util.AlertIntegrationFactoryUtils;
import org.springframework.stereotype.Service;

/**
 * @create 2023/12/22 15:33
 */
@Service("prometheusAlertIntegrationService")
public class PrometheusAlertIntegrationService extends AlertIntegrationService {
    @Override
    public AlertEvent integration(String key, String body) {
        return null;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        AlertIntegrationFactoryUtils.set(DatasourceEnum.PROMETHEUS.getCode(), this);
    }
}
