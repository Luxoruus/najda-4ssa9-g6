package com.najda.incident.controller;

import com.najda.incident.dto.AlertResponse;
import com.najda.incident.entity.enums.AlertStatus;
import com.najda.incident.security.PatientAccess;
import com.najda.incident.service.AlertService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/alerts")
@RequiredArgsConstructor
public class AlertController {

    private final AlertService alertService;
    private final PatientAccess patientAccess;

    /** GET /api/v1/alerts?status=PENDING : 200 */
    @GetMapping
    public List<AlertResponse> list(@RequestParam(required = false) AlertStatus status) {
        return alertService.list(status).stream().map(AlertResponse::from).toList();
    }

    /** GET /api/v1/alerts/{id} : 200, 404 (utile pour les tests) */
    @GetMapping("/{id}")
    public AlertResponse get(@PathVariable Long id) {
        return AlertResponse.from(alertService.get(id));
    }

    /** POST /api/v1/alerts/{id}/confirm : 201 (incident cree), 404, 409 */
    @PostMapping("/{id}/confirm")
    @ResponseStatus(HttpStatus.CREATED)
    public AlertResponse confirm(@PathVariable Long id) {
        return AlertResponse.from(alertService.confirm(id));
    }

    /** POST /api/v1/alerts/{id}/cancel : 200, 403 (autre patient), 404, 409 */
    @PostMapping("/{id}/cancel")
    public AlertResponse cancel(@PathVariable Long id) {
        // une famille ou une personne agee ne peut annuler que l'alerte de son patient
        patientAccess.check(alertService.get(id).getPatientId());
        return AlertResponse.from(alertService.cancel(id));
    }
}
