package tn.esprit.najda.livetrackingservice.messaging.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Consumed from dispatch.events (routing key dispatch.transport.started).
 * destinationLatitude/Longitude are the hospital coordinates for this event type.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PatientTransportStartedEvent(
        String eventId,
        String eventType,
        String dispatchId,
        String incidentId,
        String ambulanceId,
        String hospitalId,
        Double ambulanceLatitude,
        Double ambulanceLongitude,
        Double destinationLatitude,
        Double destinationLongitude,
        Instant occurredAt
) {}
