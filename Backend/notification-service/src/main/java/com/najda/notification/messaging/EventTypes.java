package com.najda.notification.messaging;

import java.util.Map;

/** Type d'evenement : champ eventType du message, sinon deduit de la routing key. */
public final class EventTypes {

    private static final Map<String, String> BY_ROUTING_KEY = Map.ofEntries(
            Map.entry("incident.created", "IncidentCreated"),
            Map.entry("incident.cancelled", "IncidentCancelled"),
            Map.entry("incident.closed", "IncidentClosed"),
            Map.entry("dispatch.ambulance.assigned", "AmbulanceAssigned"),
            Map.entry("dispatch.no.ambulance", "NoAmbulanceAvailable"),
            Map.entry("dispatch.ambulance.onsite", "AmbulanceOnSite"),
            Map.entry("dispatch.transport.started", "PatientTransportStarted"),
            Map.entry("dispatch.patient.delivered", "PatientDelivered"),
            Map.entry("dispatch.completed", "DispatchCompleted"),
            Map.entry("dispatch.cancelled", "DispatchCancelled"),
            Map.entry("tracking.eta.updated", "EtaUpdated"));

    private EventTypes() {
    }

    public static String resolve(Object eventTypeField, String routingKey) {
        if (eventTypeField != null && !String.valueOf(eventTypeField).isBlank()) {
            return String.valueOf(eventTypeField);
        }
        return routingKey == null ? null : BY_ROUTING_KEY.get(routingKey);
    }
}
