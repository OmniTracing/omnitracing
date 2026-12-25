package io.omnitracing.alerthub.web.controller;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.config.KafkaTopicConfig;
import io.omnitracing.alerthub.dto.AlertWebhookKafkaDTO;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.web.ApiRequestSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.util.concurrent.ListenableFuture;
import org.springframework.util.concurrent.ListenableFutureCallback;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 告警webhook
 */
@Slf4j
@RestController
@RequestMapping("/event/push/alert")
public class IntegrationController {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    /**
     * @param key    groupId
     * @param source 来源,如夜莺、Prometheus，cms等
     * @param body   消息体
     */
    @PostMapping("/webhook")
    public BaseResponse<Boolean> webhook(@RequestParam("ik") String key, @RequestParam("source") String source, @RequestBody String body) {
        // 发到kafka
        AlertWebhookKafkaDTO dto = new AlertWebhookKafkaDTO(key, source, body);
        ListenableFuture<SendResult<String, String>> sendResult = kafkaTemplate.send(KafkaTopicConfig.ALERTHUB_WEBHOOK_TOPIC, JSON.toJSONString(dto));
        sendResult.addCallback(new ListenableFutureCallback<SendResult<String, String>>() {
            @Override
            public void onFailure(Throwable throwable) {
                log.error("alert webhook send kafka fail:", throwable);
            }

            @Override
            public void onSuccess(SendResult<String, String> stringStringSendResult) {
                log.info("alert webhook send success:{}", stringStringSendResult.getProducerRecord());
            }
        });
        return ApiRequestSession.createResponse(id -> BaseResponse.build(true));
    }

}
