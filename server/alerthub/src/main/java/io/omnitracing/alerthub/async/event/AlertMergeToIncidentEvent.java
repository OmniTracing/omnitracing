package io.omnitracing.alerthub.async.event;

import io.omnitracing.alerthub.cache.object.ActiveIncident;
import lombok.Data;

@Data
public class AlertMergeToIncidentEvent implements Event {

    private AlertEvent mergedEvent;

    private ActiveIncident targetIncident;

    public static AlertMergeToIncidentEvent toIncidentEvent(AlertEvent mergedEvent, ActiveIncident targetIncident) {
        AlertMergeToIncidentEvent event = new AlertMergeToIncidentEvent();
        event.setMergedEvent(mergedEvent);
        event.setTargetIncident(targetIncident);
        return event;
    }


}
