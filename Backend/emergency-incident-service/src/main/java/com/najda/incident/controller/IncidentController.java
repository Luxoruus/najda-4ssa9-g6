package com.najda.incident.controller;

import com.najda.incident.dto.*;
import com.najda.incident.entity.Incident;
import com.najda.incident.entity.enums.IncidentStatus;
import com.najda.incident.entity.enums.Priority;
import com.najda.incident.service.IncidentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/** Pas de DELETE : un incident ne se supprime pas, il s'annule ou se cloture (tracabilite). */
@RestController
@RequestMapping("/api/v1/incidents")
@RequiredArgsConstructor
public class IncidentController {

    private final IncidentService incidentService;

    /** POST /api/v1/incidents : 201, 400, 409 (incident deja actif) */
    @PostMapping
    public ResponseEntity<IncidentResponse> create(@Valid @RequestBody CreateIncidentRequest request) {
        Incident incident = incidentService.createManual(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(incident.getId()).toUri();
        return ResponseEntity.created(location).body(IncidentResponse.from(incident));
    }

    /** GET /api/v1/incidents?status=&priority= : 200 */
    @GetMapping
    public List<IncidentResponse> list(@RequestParam(required = false) IncidentStatus status,
                                       @RequestParam(required = false) Priority priority) {
        return incidentService.list(status, priority).stream().map(IncidentResponse::from).toList();
    }

    /** GET /api/v1/incidents/{id} : 200 (avec position de l'ambulance), 404 */
    @GetMapping("/{id}")
    public IncidentResponse get(@PathVariable Long id) {
        return incidentService.getDetails(id);
    }

    /** PATCH /api/v1/incidents/{id}/priority : 200, 400, 404, 409 */
    @PatchMapping("/{id}/priority")
    public IncidentResponse changePriority(@PathVariable Long id, @Valid @RequestBody PriorityRequest request) {
        return IncidentResponse.from(incidentService.changePriority(id, request.priority()));
    }

    /** POST /api/v1/incidents/{id}/cancel : 200, 404, 409 */
    @PostMapping("/{id}/cancel")
    public IncidentResponse cancel(@PathVariable Long id, @Valid @RequestBody(required = false) CancelRequest request) {
        return IncidentResponse.from(incidentService.cancel(id, request == null ? null : request.reason()));
    }

    /** POST /api/v1/incidents/{id}/close : 200, 404, 409 */
    @PostMapping("/{id}/close")
    public IncidentResponse close(@PathVariable Long id, @Valid @RequestBody(required = false) CancelRequest request) {
        return IncidentResponse.from(incidentService.close(id, request == null ? null : request.reason()));
    }

    /** GET /api/v1/incidents/{id}/history : 200, 404 */
    @GetMapping("/{id}/history")
    public List<StatusHistoryResponse> history(@PathVariable Long id) {
        return incidentService.history(id);
    }
}
