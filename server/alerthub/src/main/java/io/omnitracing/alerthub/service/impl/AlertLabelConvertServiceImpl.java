package io.omnitracing.alerthub.service.impl;

import io.omnitracing.alerthub.util.transform.DataTransformer;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.AlertLabelConvertService;
import io.omnitracing.alerthub.service.impl.integration.TcopAlertIntegrationServiceImpl;
import io.omnitracing.alerthub.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * @date 2026/2/24
 * @description 告警通知标签填充service
 */
@Slf4j
@Service
public class AlertLabelConvertServiceImpl implements AlertLabelConvertService {

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    /**
     * 填充非标准字段
     *
     * @param labels
     * @param body
     * @return
     */
    @Override
    public void filledLabelsByAlertBody(Map<String, String> labels, String body,Class handleClass) {
        try {
            String convertRule = StringUtils.EMPTY;
            if (TcopAlertIntegrationServiceImpl.class.equals(handleClass)) {
                convertRule = apolloApplicationConfig.getTcopLabelsConvertRule();
            }
            if (StringUtils.isBlank(convertRule)) {
                return;
            }
            String labelsJson = DataTransformer.evaluate(body, convertRule, new HashMap<>());
            Map<String,String> labelsMap = JsonUtils.toMap(labelsJson,String.class,String.class);
            for (String key : labelsMap.keySet()) {
                String value = labelsMap.get(key);
                if (StringUtils.isNotBlank(value)) {
                    labels.put(key, value);
                }
            }
        } catch (Exception e) {
            log.error("transform error, body={}, e", body, e);
        }
    }

}
