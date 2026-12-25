package io.omnitracing.alerthub.async.event;

import io.omnitracing.alerthub.cache.object.ActiveIncident;
import lombok.Data;

/**
 * @create 2024/12/3 10:48
 * @description 触发新故障事件
 */
@Data
public class IncidentTriggeredEvent implements Event {

    private ActiveIncident targetIncident;

    public static IncidentTriggeredEvent toIncidentEvent(ActiveIncident activeIncident) {
        IncidentTriggeredEvent event = new IncidentTriggeredEvent();
        event.setTargetIncident(activeIncident);
        return event;
    }

}
