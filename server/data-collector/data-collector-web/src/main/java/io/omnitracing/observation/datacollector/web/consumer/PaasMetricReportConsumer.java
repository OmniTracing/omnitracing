package io.omnitracing.observation.datacollector.web.consumer;

import io.omnitracing.common.util.JsonUtils;
import io.omnitracing.observation.datacollector.web.common.cons.KafkaTopicConstants;
import io.omnitracing.observation.datacollector.web.dto.report.PaasReportMetric;
import io.omnitracing.observation.datacollector.web.service.MetricReport;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @create 2024/12/16 19:44
 */
@Component
@Slf4j
public class PaasMetricReportConsumer {

    @Autowired
    private MetricReport metricReport;

    @KafkaListener(topics = KafkaTopicConstants.PAAS_METRIC_KAFKA_TOPIC)
    public void consume(@Payload String body) {
        if (StringUtils.isBlank(body)) {
            return;
        }
        try {
            List<PaasReportMetric> list = JsonUtils.toList(body, PaasReportMetric.class);
            if (CollectionUtils.isEmpty(list)) {
                log.info("report metric is null, body={}", body);
                return;
            }
            metricReport.reportPaasMetric(list);
        } catch (Exception e) {
            log.error("Failed to consume the message: {}", body, e);
        }
    }
}
