package com.najda.incident;

import com.najda.incident.entity.enums.IncidentStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests unitaires du cycle de vie (sans base ni RabbitMQ). */
class IncidentStatusTest {

    @Test
    void transitionsAutorisees() {
        assertTrue(IncidentStatus.OPEN.canMoveTo(IncidentStatus.DISPATCHED));
        assertTrue(IncidentStatus.OPEN.canMoveTo(IncidentStatus.WAITING_AMBULANCE));
        assertTrue(IncidentStatus.WAITING_AMBULANCE.canMoveTo(IncidentStatus.DISPATCHED));
        assertTrue(IncidentStatus.AT_HOSPITAL.canMoveTo(IncidentStatus.CLOSED));
    }

    @Test
    void transitionsInterdites() {
        assertFalse(IncidentStatus.CANCELLED.canMoveTo(IncidentStatus.CLOSED));
        assertFalse(IncidentStatus.CLOSED.canMoveTo(IncidentStatus.OPEN));
        assertFalse(IncidentStatus.TRANSPORTING.canMoveTo(IncidentStatus.CANCELLED));
    }
}
