package com.najda.notification;

import com.najda.notification.messaging.EventTypes;
import com.najda.notification.service.TemplateRenderer;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TemplateRendererTest {

    private final TemplateRenderer renderer = new TemplateRenderer();

    @Test
    void remplaceLesVariables() {
        String out = renderer.render("Ambulance {plateNumber} : arrivee dans {eta} min",
                Map.of("plateNumber", "123 TU 4567", "eta", "7"));
        assertEquals("Ambulance 123 TU 4567 : arrivee dans 7 min", out);
    }

    @Test
    void valeurManquanteRemplaceeParPointDInterrogation() {
        assertEquals("Destination : ?", renderer.render("Destination : {hospitalName}", Map.of()));
    }

    @Test
    void typeDeduitDeLaRoutingKeySiAbsent() {
        assertEquals("NoAmbulanceAvailable", EventTypes.resolve(null, "dispatch.no.ambulance"));
        assertEquals("IncidentCreated", EventTypes.resolve("IncidentCreated", "incident.created"));
    }
}
