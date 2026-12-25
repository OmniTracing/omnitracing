package io.omnitracing.alerthub.util;

import io.omnitracing.alerthub.service.AlertIntegrationService;
import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * 告警集成工厂
 * @create 2023/12/19 11:36
 */
public class AlertIntegrationFactoryUtils {

    private static final Map<String, AlertIntegrationService> MAP = new HashMap<>();

    public static void set(String key, AlertIntegrationService alertIntegrationService) {
        MAP.put(key, alertIntegrationService);
    }

    public static AlertIntegrationService get(String key){
        if (StringUtils.isBlank(key)) {
            return null;
        }
        return MAP.get(key);
    }
}
