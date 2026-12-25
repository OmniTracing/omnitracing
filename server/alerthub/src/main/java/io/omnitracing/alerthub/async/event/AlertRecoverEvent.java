package io.omnitracing.alerthub.async.event;

/**
 * 告警恢复事件
 * @create 2023/12/27 16:20
 */
public class AlertRecoverEvent implements Event {

    AlertEvent event;

    public static AlertRecoverEvent toRecoverEvent(AlertEvent event) {
        AlertRecoverEvent e = new AlertRecoverEvent();
        e.event = event;
        return e;
    }

    public AlertEvent getEvent() {
        return event;
    }
}
