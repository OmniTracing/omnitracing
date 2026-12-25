package io.omnitracing.alerthub.async.event;

import io.omnitracing.alerthub.cache.object.ActiveIncident;

/**
 * 故障恢复事件
 */
public class IncidentRecoverEvent implements Event {

    ActiveIncident incident;

    public IncidentRecoverEvent(ActiveIncident incident) {
        this.incident = incident;
    }

    public static IncidentRecoverEvent toRecoverEvent(ActiveIncident incident) {
        IncidentRecoverEvent e = new IncidentRecoverEvent(incident);
        return e;
    }

    public ActiveIncident getIncident() {
        return incident;
    }

}
