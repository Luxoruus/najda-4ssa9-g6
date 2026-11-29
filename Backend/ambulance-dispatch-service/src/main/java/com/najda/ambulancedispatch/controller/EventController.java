package com.najda.ambulancedispatch.controller;

import com.najda.ambulancedispatch.dto.DispatchResponse;
import com.najda.ambulancedispatch.dto.OutboxEventResponse;
import com.najda.ambulancedispatch.event.DispatchEventListener;
import com.najda.ambulancedispatch.event.IncidentCreatedEvent;
import com.najda.ambulancedispatch.event.IncidentStatusChangedEvent;
import com.najda.ambulancedispatch.mapper.DispatchMapper;
import com.najda.ambulancedispatch.repository.OutboxEventRepository;
import com.najda.ambulancedispatch.service.DispatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
@Tag(name = "4. Events", description = "Consultation de l'outbox et simulation d'événements RabbitMQ")
public class EventController {

    private final OutboxEventRepository outboxEventRepository;
    private final DispatchService dispatchService;
    private final DispatchEventListener dispatchEventListener;

    @GetMapping("/outbox")
    @Operation(summary = "Lister les événements émis (filtrable par patientId)")
    public List<OutboxEventResponse> getOutbox(@RequestParam(required = false) Long patientId) {
        var events = patientId != null
                ? outboxEventRepository.findByPatientIdOrderByCreatedAtDesc(patientId)
                : outboxEventRepository.findAllByOrderByCreatedAtDesc();
        return events.stream().map(DispatchMapper::toOutboxResponse).toList();
    }

    @PostMapping("/simulate/incident-created")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Simuler un événement IncidentCreated")
    public DispatchResponse simulateIncidentCreated(@Valid @RequestBody IncidentCreatedEvent event) {
        return dispatchService.autoDispatchFromEvent(event);
    }

    @PostMapping("/simulate/incident-cancelled")
    @Operation(summary = "Simuler un événement IncidentCancelled")
    public void simulateIncidentCancelled(@Valid @RequestBody IncidentStatusChangedEvent event) {
        dispatchEventListener.onIncidentStatusChanged(new IncidentStatusChangedEvent(
                event.eventId(), "IncidentCancelled", event.incidentId(), event.patientId(), event.reason()
        ));
    }
}
