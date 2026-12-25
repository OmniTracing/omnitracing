package io.omnitracing.alerthub.config;

/**
 * @create 2024/1/4 17:13
 */
public class KafkaTopicConfig {

    /**
     * 错误日志topic
     */
    public static final String ERROR_NOTIFICATION_TOPIC = "error_notification";

    /**
     * 告警通知topic
     */
    public static final String ALERT_NOTIFY_TOPIC = "alert_notify_topic";

    /**
     * 告警webhook topic
     */
    public static final String ALERTHUB_WEBHOOK_TOPIC = "alerthub_webhook_topic";

}
