//package io.omnitracing.alerthub.comsumer;
//
//import io.omnitracing.alerthub.DatasourceEnum;
//import io.omnitracing.alerthub.common.bo.req.CommonRequestBO;
//import io.omnitracing.alerthub.common.enums.WebRequestContextEnum;
//import io.omnitracing.alerthub.config.KafkaTopicConfig;
//import io.omnitracing.alerthub.config.interceptor.WebRequestContext;
//import io.omnitracing.alerthub.service.AlertIntegrationService;
//import io.omnitracing.alerthub.util.AlertIntegrationFactoryUtils;
//import lombok.extern.slf4j.Slf4j;
//import org.apache.commons.lang3.StringUtils;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Qualifier;
//import org.springframework.kafka.annotation.KafkaListener;
//import org.springframework.messaging.handler.annotation.Payload;
//import org.springframework.stereotype.Component;
//
//import java.util.UUID;
//import java.util.concurrent.Executor;
//
///**
// * @create 2024/1/4 17:23
// */
//@Component
//@Slf4j
//public class AlertEventConsumer {
//
//    @Autowired
//    @Qualifier("asyncTaskExecutor")
//    private Executor asyncTaskExecutor;
//
//    /**
//     * 消费者
//     *
//     * @param body
//     */
//    @KafkaListener(topics = KafkaTopicConfig.ERROR_NOTIFICATION_TOPIC)
//    public void consume(@Payload String body) {
//        if (StringUtils.isBlank(body)) {
//            return;
//        }
//        try {
//            // 替换 ERROR标签，避免重复打印错误日志
//            body = body.replaceAll("\\[ERROR\\]", "[ERROR-]");
//            // 上下文
//            CommonRequestBO request = new CommonRequestBO();
//            request.setTraceId(UUID.randomUUID().toString());
//            WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, request);
//            log.info("AlertEventConsumer body={}", body);
//            AlertIntegrationService alertIntegrationService = AlertIntegrationFactoryUtils.get(DatasourceEnum.ERROR_LOG.getCode());
//            if (alertIntegrationService == null) {
//                return;
//            }
//            String finalBody = body;
//            asyncTaskExecutor.execute(() -> {
//                WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, request);
//                alertIntegrationService.handleEvent(null, finalBody);
//                WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, null);
//            });
//        } catch (Exception e) {
//            log.error("处理错误日志失败:{}", body);
//        } finally {
//            WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, null);
//        }
//
//    }
//}
