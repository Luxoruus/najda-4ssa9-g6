package com.najda.ambulancedispatch;

import com.najda.ambulancedispatch.config.RabbitConfig;
import com.najda.ambulancedispatch.entity.*;
import com.najda.ambulancedispatch.event.*;
import com.najda.ambulancedispatch.exception.ConflictException;
import com.najda.ambulancedispatch.repository.*;
import com.najda.ambulancedispatch.service.DispatchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests on Spring Boot 4.1.2 + H2 (PostgreSQL mode)
 * testing /api/v1 CRUD, PostGIS fallback nearest search, patientId center,
 * lifecycle transitions, Actuator health/info, and Swagger OpenAPI.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AmbulanceDispatchApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @Autowired private OutboxEventRepository outboxEventRepository;
    @Autowired private ProcessedEventRepository processedEventRepository;
    @Autowired private PendingIncidentRetryRepository retryRepository;
    @Autowired private DispatchRepository dispatchRepository;
    @Autowired private AmbulanceRepository ambulanceRepository;
    @Autowired private CrewRepository crewRepository;
    @Autowired private DispatchService dispatchService;
    @Autowired private DispatchEventListener dispatchEventListener;
    @Autowired private MessageConverter jsonMessageConverter;

    @Autowired @Qualifier("incidentEventsBinding") private Binding incidentEventsBinding;
    @Autowired @Qualifier("incidentCancelledBinding") private Binding incidentCancelledBinding;
    @Autowired @Qualifier("incidentClosedBinding") private Binding incidentClosedBinding;
    @Autowired @Qualifier("trackingEventsBinding") private Binding trackingEventsBinding;
    @Autowired @Qualifier("arrivalBinding") private Binding arrivalBinding;

    @BeforeEach
    void cleanDb() {
        outboxEventRepository.deleteAll();
        processedEventRepository.deleteAll();
        retryRepository.deleteAll();
        dispatchRepository.deleteAll();
        ambulanceRepository.deleteAll();
        crewRepository.deleteAll();
    }

    private long postAndGetId(String url, String body) throws Exception {
        String json = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(json).get("id").asLong();
    }

    private long createAmbulance(String plate, String type, double lat, double lng) throws Exception {
        return postAndGetId("/api/v1/ambulances", """
                {
                  "plateNumber": "%s",
                  "type": "%s",
                  "status": "AVAILABLE",
                  "baseName": "Base %s",
                  "latitude": %s,
                  "longitude": %s
                }
                """.formatted(plate, type, plate, lat, lng));
    }

    private long createActiveCrew(long ambulanceId, String keycloakUserId) throws Exception {
        return postAndGetId("/api/v1/crews", """
                {
                  "name": "Crew Amb %d",
                  "ambulanceId": %d,
                  "active": true,
                  "members": [
                    {"fullName": "Chauffeur Test", "role": "DRIVER", "phone": "+216 55 000 001", "keycloakUserId": "drv-%d"},
                    {"fullName": "Param Test", "role": "PARAMEDIC", "phone": "+216 55 000 002", "keycloakUserId": "%s"}
                  ]
                }
                """.formatted(ambulanceId, ambulanceId, ambulanceId, keycloakUserId));
    }

    @Test
    void ambulanceCrudDuplicatePlateAndNearestSearch() throws Exception {
        long nearId = createAmbulance("SAMU-NEAR-01", "MEDICALIZED", 36.8100, 10.1600);
        createActiveCrew(nearId, "param-1");
        long farId = createAmbulance("SAMU-FAR-02", "BASIC", 36.8800, 10.3200);
        createActiveCrew(farId, "param-2");

        // Duplicate plateNumber -> 409 Conflict
        mvc.perform(post("/api/v1/ambulances").contentType(MediaType.APPLICATION_JSON).content("""
                {
                  "plateNumber": "samu-near-01",
                  "type": "BASIC",
                  "baseName": "Dup",
                  "latitude": 36.8,
                  "longitude": 10.1
                }
                """))
                .andExpect(status().isConflict());

        // Nearest search sorts nearId first
        mvc.perform(get("/api/v1/ambulances/nearest")
                        .param("lat", "36.8120")
                        .param("lng", "10.1620")
                        .param("radiusKm", "30")
                        .param("onlyWithActiveCrew", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(nearId))
                .andExpect(jsonPath("$[0].hasActiveCrew").value(true))
                .andExpect(jsonPath("$[0].distanceKm", lessThan(1.0)));

        // Live GPS update + status update
        mvc.perform(patch("/api/v1/ambulances/" + nearId + "/location")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"latitude\":36.8150,\"longitude\":10.1680}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latitude").value(36.8150));

        mvc.perform(patch("/api/v1/ambulances/" + farId + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OFFLINE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OFFLINE"));
    }

    @Test
    void crewRulesPreventTwoActiveCrewsOnSameAmbulance() throws Exception {
        long ambId = createAmbulance("SAMU-CREW-01", "BASIC", 36.80, 10.16);
        long crewId = createActiveCrew(ambId, "param-crew-1");

        mvc.perform(post("/api/v1/crews").contentType(MediaType.APPLICATION_JSON).content("""
                {
                  "name": "Duplicate Active Crew",
                  "ambulanceId": %d,
                  "active": true,
                  "members": [
                    {"fullName": "Driver 2", "role": "DRIVER", "phone": "+216 55 111 222"}
                  ]
                }
                """.formatted(ambId)))
                .andExpect(status().isConflict());

        mvc.perform(patch("/api/v1/crews/" + crewId + "/activation").param("active", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void autoDispatchPatientCenterLifecycleReassignAndRelease() throws Exception {
        long amb1 = createAmbulance("SAMU-TUN-10", "MEDICALIZED", 36.8065, 10.1580);
        createActiveCrew(amb1, "param-tun-10");

        long amb2 = createAmbulance("SAMU-ARI-20", "BASIC", 36.8625, 10.1956);
        createActiveCrew(amb2, "param-ari-20");

        String dispatchJson = mvc.perform(post("/api/v1/dispatches/auto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "patientId": 42,
                                  "incidentId": 9001,
                                  "pickupLat": 36.8100,
                                  "pickupLng": 10.1600,
                                  "patientAddress": "Bab Saadoun, Tunis",
                                  "severity": "CRITICAL",
                                  "requiredType": "MEDICALIZED",
                                  "requiredSpecialty": "CARDIOLOGY"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.patientId").value(42))
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.ambulance.id").value(amb1))
                .andExpect(jsonPath("$.ambulance.status").value("BUSY"))
                .andExpect(jsonPath("$.hospital.name", containsString("Rabta")))
                .andExpect(jsonPath("$.routes", hasSize(2)))
                .andReturn().getResponse().getContentAsString();

        long dispatchId = mapper.readTree(dispatchJson).get("id").asLong();

        // Duplicate active dispatch for same patientId -> 409
        mvc.perform(post("/api/v1/dispatches/auto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":42,\"pickupLat\":36.8100,\"pickupLng\":10.1600}"))
                .andExpect(status().isConflict());

        // Patient-centric + paramedic current mission endpoints
        mvc.perform(get("/api/v1/dispatches/patient/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(get("/api/v1/dispatches/patient/42/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(dispatchId));

        mvc.perform(get("/api/v1/dispatches/current").param("paramedicUserId", "param-tun-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(dispatchId));

        // Operator reassigns amb1 -> amb2
        mvc.perform(patch("/api/v1/dispatches/" + dispatchId + "/reassign/" + amb2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ambulance.id").value(amb2));

        mvc.perform(get("/api/v1/ambulances/" + amb1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // Forbidden transition ASSIGNED -> COMPLETED -> 409 Conflict
        mvc.perform(patch("/api/v1/dispatches/" + dispatchId + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isConflict());

        // Full lifecycle
        for (String step : new String[]{"EN_ROUTE", "ON_SITE", "TRANSPORTING", "AT_HOSPITAL", "COMPLETED"}) {
            mvc.perform(patch("/api/v1/dispatches/" + dispatchId + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"" + step + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(step));
        }

        mvc.perform(get("/api/v1/ambulances/" + amb2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        mvc.perform(delete("/api/v1/ambulances/" + amb2))
                .andExpect(status().isConflict());

        String outboxJson = mvc.perform(get("/api/v1/events/outbox").param("patientId", "42"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode events = mapper.readTree(outboxJson);
        org.junit.jupiter.api.Assertions.assertTrue(events.size() >= 6);
    }

    @Test
    void manualDispatchCancelSimulationActuatorAndSwagger() throws Exception {
        long ambId = createAmbulance("SAMU-MAN-99", "BASIC", 36.82, 10.18);
        createActiveCrew(ambId, "param-man-99");

        long dispatchId = postAndGetId("/api/v1/dispatches", """
                {
                  "patientId": 77,
                  "ambulanceId": %d,
                  "incidentId": 5001,
                  "pickupLat": 36.8250,
                  "pickupLng": 10.1850,
                  "patientAddress": "Centre Ville Tunis"
                }
                """.formatted(ambId));

        mvc.perform(post("/api/v1/dispatches/" + dispatchId + "/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Fausse alerte\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mvc.perform(post("/api/v1/events/simulate/incident-created")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventId": "evt-test-88",
                                  "patientId": 88,
                                  "incidentId": 6001,
                                  "latitude": 36.8220,
                                  "longitude": 10.1820,
                                  "address": "Tunis",
                                  "severity": "HIGH"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.patientId").value(88));

        mvc.perform(get("/api/v1/dispatches/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmbulances").value(1));

        mvc.perform(post("/api/v1/dispatches/auto").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.patientId").exists());

        mvc.perform(get("/api/v1/dispatches/99999"))
                .andExpect(status().isNotFound());

        // Actuator Health + Info + Swagger OpenAPI
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.pendingEvents.status").value("UP"));

        mvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.owner").value("Meriem Gadrib"));

        mvc.perform(get("/v3/api-docs/0-all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/dispatches/auto']").exists());
    }

    @Test
    void dispatchEventIncludesCoordinatesAndReasonForLiveTracking() throws Exception {
        long ambId = createAmbulance("SAMU-COORD-01", "MEDICALIZED", 36.8065, 10.1580);
        createActiveCrew(ambId, "param-coord-01");

        String dispatchJson = mvc.perform(post("/api/v1/dispatches/auto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "patientId": 101,
                                  "incidentId": 2001,
                                  "pickupLat": 36.8190,
                                  "pickupLng": 10.1650,
                                  "patientAddress": "Mutuelleville, Tunis",
                                  "severity": "CRITICAL",
                                  "requiredSpecialty": "CARDIOLOGY"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long dispatchId = mapper.readTree(dispatchJson).get("id").asLong();

        mvc.perform(patch("/api/v1/dispatches/" + dispatchId + "/status")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ON_SITE\"}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/v1/dispatches/" + dispatchId + "/status")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"TRANSPORTING\"}"))
                .andExpect(status().isOk());

        String outboxJson = mvc.perform(get("/api/v1/events/outbox").param("patientId", "101"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode events = mapper.readTree(outboxJson);

        JsonNode assignedPayload = null;
        JsonNode transportPayload = null;
        for (JsonNode ev : events) {
            String type = ev.get("eventType").asText();
            if ("AmbulanceAssigned".equals(type)) {
                assignedPayload = mapper.readTree(ev.get("payloadJson").asText());
            } else if ("PatientTransportStarted".equals(type)) {
                transportPayload = mapper.readTree(ev.get("payloadJson").asText());
            }
        }
        assertNotNull(assignedPayload);
        assertEquals(36.8065, assignedPayload.get("ambulanceLatitude").asDouble(), 0.0001);
        assertEquals(10.1580, assignedPayload.get("ambulanceLongitude").asDouble(), 0.0001);
        assertEquals(36.8190, assignedPayload.get("destinationLatitude").asDouble(), 0.0001);
        assertEquals(10.1650, assignedPayload.get("destinationLongitude").asDouble(), 0.0001);

        assertNotNull(transportPayload);
        assertEquals(36.8033, transportPayload.get("destinationLatitude").asDouble(), 0.0001);
        assertEquals(10.1530, transportPayload.get("destinationLongitude").asDouble(), 0.0001);
    }

    @Test
    void rabbitTopologyAndCrossServiceDeserializationWorkCorrectly() {
        assertEquals(RabbitConfig.INCIDENT_QUEUE, incidentEventsBinding.getDestination());
        assertEquals("incident.created", incidentEventsBinding.getRoutingKey());

        assertEquals(RabbitConfig.INCIDENT_STATUS_QUEUE, incidentCancelledBinding.getDestination());
        assertEquals("incident.cancelled", incidentCancelledBinding.getRoutingKey());

        assertEquals(RabbitConfig.INCIDENT_STATUS_QUEUE, incidentClosedBinding.getDestination());
        assertEquals("incident.closed", incidentClosedBinding.getRoutingKey());

        assertEquals(RabbitConfig.TRACKING_QUEUE, trackingEventsBinding.getDestination());
        assertEquals("tracking.ambulance.location.updated", trackingEventsBinding.getRoutingKey());

        assertEquals(RabbitConfig.ARRIVAL_QUEUE, arrivalBinding.getDestination());
        assertEquals("tracking.ambulance.arrived", arrivalBinding.getRoutingKey());

        // Simulate Emergency Incident Service message with foreign __TypeId__ and severity LOW
        MessageProperties incidentProps = new MessageProperties();
        incidentProps.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        incidentProps.setHeader("__TypeId__", "com.najda.incident.event.IncidentEvent");
        incidentProps.setInferredArgumentType(IncidentCreatedEvent.class);
        String incidentJson = """
                {"eventId":"evt-inc-1","eventType":"IncidentCreated","incidentId":501,"patientId":12,
                 "latitude":36.81,"longitude":10.16,"severity":"LOW","requiredType":"BASIC",
                 "requiredSpecialty":"CARDIOLOGY","reason":"Chute","occurredAt":"2026-12-06T09:00:00Z"}
                """;
        Object convertedCreated = jsonMessageConverter.fromMessage(
                new Message(incidentJson.getBytes(StandardCharsets.UTF_8), incidentProps));
        assertInstanceOf(IncidentCreatedEvent.class, convertedCreated);
        IncidentCreatedEvent createdEvent = (IncidentCreatedEvent) convertedCreated;
        assertEquals(SeverityLevel.LOW, createdEvent.severity());
        assertEquals(501L, createdEvent.incidentId());

        MessageProperties statusProps = new MessageProperties();
        statusProps.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        statusProps.setHeader("__TypeId__", "com.najda.incident.event.IncidentEvent");
        statusProps.setInferredArgumentType(IncidentStatusChangedEvent.class);
        String cancelJson = """
                {"eventId":"evt-inc-2","eventType":"IncidentCancelled","incidentId":501,"patientId":12,
                 "reason":"Fausse alerte","occurredAt":"2026-12-06T09:01:00Z"}
                """;
        Object convertedCancel = jsonMessageConverter.fromMessage(
                new Message(cancelJson.getBytes(StandardCharsets.UTF_8), statusProps));
        assertInstanceOf(IncidentStatusChangedEvent.class, convertedCancel);
        assertEquals("IncidentCancelled", ((IncidentStatusChangedEvent) convertedCancel).eventType());

        // Simulate Live Tracking Service AmbulanceArrivedEvent (String IDs, destinationId, no targetType)
        MessageProperties arrivedProps = new MessageProperties();
        arrivedProps.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        arrivedProps.setHeader("__TypeId__", "tn.esprit.najda.livetrackingservice.messaging.event.AmbulanceArrivedEvent");
        arrivedProps.setInferredArgumentType(AmbulanceArrivedEvent.class);
        String arrivedJson = """
                {"eventId":"evt-arr-1","eventType":"AmbulanceArrived","ambulanceId":"15","incidentId":"501",
                 "dispatchId":"88","destinationId":"12","latitude":36.81,"longitude":10.16}
                """;
        Object convertedArrived = jsonMessageConverter.fromMessage(
                new Message(arrivedJson.getBytes(StandardCharsets.UTF_8), arrivedProps));
        assertInstanceOf(AmbulanceArrivedEvent.class, convertedArrived);
        AmbulanceArrivedEvent arrivedEvent = (AmbulanceArrivedEvent) convertedArrived;
        assertEquals(15L, arrivedEvent.ambulanceId());
        assertEquals(88L, arrivedEvent.dispatchId());
        assertEquals(501L, arrivedEvent.incidentId());
        assertNull(arrivedEvent.targetType());
    }

    @Test
    void noAmbulancePersistsOutboxAndRetryAndCancellationResolvesRetry() {
        IncidentCreatedEvent event = new IncidentCreatedEvent(
                "evt-no-amb-1", 55L, 7777L, 36.81, 10.16, "Tunis",
                SeverityLevel.LOW, AmbulanceType.BASIC, null);

        assertThrows(ConflictException.class, () -> dispatchService.autoDispatchFromEvent(event));

        assertEquals(1, outboxEventRepository.findByPatientIdOrderByCreatedAtDesc(55L).size());
        assertEquals("NoAmbulanceAvailable", outboxEventRepository.findByPatientIdOrderByCreatedAtDesc(55L).get(0).getEventType());
        assertEquals(1, retryRepository.findByIncidentIdAndResolvedFalse(7777L).size());

        // Cancel incident before any ambulance is dispatched -> pending retry must be resolved
        dispatchEventListener.onIncidentStatusChanged(new IncidentStatusChangedEvent(
                "evt-cancel-retry-1", "IncidentCancelled", 7777L, 55L, "Fausse alerte"));

        assertTrue(retryRepository.findByIncidentIdAndResolvedFalse(7777L).isEmpty());
        assertTrue(retryRepository.findAll().get(0).isResolved());
    }

    @Test
    void stalePositionFallbackArrivalWithoutTargetTypeAndCrewUnassignRules() throws Exception {
        long ambId = createAmbulance("SAMU-STALE-01", "BASIC", 36.8065, 10.1580);
        long crewId = createActiveCrew(ambId, "param-stale-01");

        // Age GPS timestamp to 30 minutes ago -> fallback must still find this AVAILABLE ambulance
        Ambulance amb = ambulanceRepository.findById(ambId).orElseThrow();
        amb.setLastPositionAt(Instant.now().minus(30, ChronoUnit.MINUTES));
        ambulanceRepository.save(amb);

        String dispatchJson = mvc.perform(post("/api/v1/dispatches/auto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "patientId": 202,
                                  "incidentId": 8888,
                                  "pickupLat": 36.8100,
                                  "pickupLng": 10.1600,
                                  "severity": "LOW"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ambulance.id").value(ambId))
                .andExpect(jsonPath("$.severity").value("LOW"))
                .andReturn().getResponse().getContentAsString();
        long dispatchId = mapper.readTree(dispatchJson).get("id").asLong();

        // Filter dispatches by incidentId
        mvc.perform(get("/api/v1/dispatches").param("incidentId", "8888"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(dispatchId));

        // Wrong HOSPITAL arrival while ASSIGNED must NOT transition to ON_SITE
        dispatchEventListener.onAmbulanceArrived(new AmbulanceArrivedEvent(
                "evt-hosp-early", ambId, dispatchId, 8888L, "1", 36.81, 10.16, "HOSPITAL"));
        assertEquals(DispatchStatus.ASSIGNED, dispatchRepository.findById(dispatchId).orElseThrow().getStatus());

        // Live Tracking arrival without targetType while ASSIGNED -> ON_SITE
        dispatchEventListener.onAmbulanceArrived(new AmbulanceArrivedEvent(
                "evt-arr-scene", ambId, dispatchId, 8888L, "202", 36.81, 10.16, null));
        assertEquals(DispatchStatus.ON_SITE, dispatchRepository.findById(dispatchId).orElseThrow().getStatus());

        // Move to TRANSPORTING then arrive without targetType -> AT_HOSPITAL
        mvc.perform(patch("/api/v1/dispatches/" + dispatchId + "/status")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"TRANSPORTING\"}"))
                .andExpect(status().isOk());

        dispatchEventListener.onAmbulanceArrived(new AmbulanceArrivedEvent(
                "evt-arr-hosp", ambId, dispatchId, 8888L, "1", 36.80, 10.15, null));
        assertEquals(DispatchStatus.AT_HOSPITAL, dispatchRepository.findById(dispatchId).orElseThrow().getStatus());

        // Cannot unassign crew while ambulance is BUSY
        mvc.perform(put("/api/v1/crews/" + crewId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Crew Amb Updated",
                                  "ambulanceId": 0,
                                  "active": true,
                                  "members": [{"fullName": "Driver", "role": "DRIVER", "phone": "+216 55 000 001"}]
                                }
                                """))
                .andExpect(status().isConflict());

        // Complete mission -> ambulance becomes AVAILABLE -> unassign crew with ambulanceId=0 succeeds
        mvc.perform(patch("/api/v1/dispatches/" + dispatchId + "/status")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk());

        mvc.perform(put("/api/v1/crews/" + crewId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Crew Amb Updated",
                                  "ambulanceId": 0,
                                  "active": true,
                                  "members": [{"fullName": "Driver", "role": "DRIVER", "phone": "+216 55 000 001"}]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ambulanceId").value(nullValue()));
    }
}
