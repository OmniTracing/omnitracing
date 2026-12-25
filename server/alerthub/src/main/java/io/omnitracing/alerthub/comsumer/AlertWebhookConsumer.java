package io.omnitracing.alerthub.comsumer;

import io.omnitracing.alerthub.common.bo.req.CommonRequestBO;
import io.omnitracing.alerthub.common.enums.WebRequestContextEnum;
import io.omnitracing.alerthub.config.KafkaTopicConfig;
import io.omnitracing.alerthub.config.interceptor.WebRequestContext;
import io.omnitracing.alerthub.dto.AlertWebhookKafkaDTO;
import io.omnitracing.alerthub.service.AlertIntegrationService;
import io.omnitracing.alerthub.util.AlertIntegrationFactoryUtils;
import io.omnitracing.alerthub.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.Executor;

/**
 * webhook 消费者
 *
 * @create 2025/9/1 19:24
 */
@Component
@Slf4j
public class AlertWebhookConsumer {

    @Autowired
    @Qualifier("asyncTaskExecutor")
    private Executor asyncTaskExecutor;

    /**
     * 消费者
     *
     * @param body
     */
    @KafkaListener(topics = KafkaTopicConfig.ALERTHUB_WEBHOOK_TOPIC)
    public void consume(@Payload String body) {
        CommonRequestBO request = new CommonRequestBO();
        request.setTraceId(UUID.randomUUID().toString());
        WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, request);

        log.info("receive alert webhook kafka message: {}", body);
        if (StringUtils.isBlank(body)) {
            return;
        }
        try {
            AlertWebhookKafkaDTO dto = JsonUtils.toObject(body, AlertWebhookKafkaDTO.class);
            if (dto == null) {
                return;
            }
            AlertIntegrationService alertIntegrationService = AlertIntegrationFactoryUtils.get(dto.getSource());
            if (alertIntegrationService == null) {
                return;
            }
            asyncTaskExecutor.execute(() -> {
                try {
                    WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, request);
                    alertIntegrationService.handleEvent(dto.getKey(), dto.getBody());
                    WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, null);
                } catch (Exception e) {
                    log.warn("Async event handling failed, kafka body:{}", body, e);
                }
            });
        } catch (Exception e) {
            log.error("处理错误日志失败:{}", body);
        } finally {
            WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, null);
        }

    }
}
