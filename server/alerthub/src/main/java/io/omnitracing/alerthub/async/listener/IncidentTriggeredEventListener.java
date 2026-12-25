package io.omnitracing.alerthub.async.listener;

import io.omnitracing.alerthub.anno.EventBusListenerAnno;
import io.omnitracing.alerthub.async.EventListener;
import io.omnitracing.alerthub.async.event.IncidentTriggeredEvent;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.client.ai.dto.IncidentAnalysisDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import org.springframework.util.concurrent.ListenableFuture;
import org.springframework.util.concurrent.ListenableFutureCallback;

/**
 * @date 2026/7/8
 * @description 故障触发事件监听器
 */
@Slf4j
@Component
public class IncidentTriggeredEventListener implements EventListener  {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    @EventBusListenerAnno(async = true)
    public void onEvent(IncidentTriggeredEvent event) {
        if (event == null || event.getTargetIncident() == null) {
            return;
        }
        ActiveIncident activeIncident = event.getTargetIncident();
        AssertUtils.isNotNull(activeIncident,"activeIncident is null");
        String incidentId = activeIncident.getIncidentId();
        String title = activeIncident.getTitle();
        log.info("IncidentTriggeredEventListener incident:{},title:{}",incidentId,title);

        IncidentAnalysisDTO incidentAnalysisDTO = IncidentAnalysisDTO.builder()
                .incidentId(incidentId)
                .eventTime(System.currentTimeMillis())
                .title(activeIncident.getTitle())
                .groupName(activeIncident.getGroupName())
                .groupId(activeIncident.getGroupId())
                .description(activeIncident.getDescription())
                .severity(activeIncident.getSeverity())
                .labels(activeIncident.getLabels())
                .build();

        ListenableFuture<SendResult<String,String>> sendResult = kafkaTemplate.send(apolloApplicationConfig.getIncidentAnalysisTopic(), JsonUtils.toString(incidentAnalysisDTO));
        sendResult.addCallback(new ListenableFutureCallback<SendResult<String, String>>() {
            @Override
            public void onFailure(Throwable throwable) {
                log.error("ai analysis msg send kafka fail:", throwable);
            }

            @Override
            public void onSuccess(SendResult<String, String> stringStringSendResult) {
            }
        });
    }
}
