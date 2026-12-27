package com.najda.patient.controller;

import com.najda.patient.dto.ContactUrgenceRequest;
import com.najda.patient.dto.ContactUrgenceResponse;
import com.najda.patient.service.ContactUrgenceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

// Contacts d'urgence d'un patient (proches à prévenir).
@RestController
@RequestMapping("/api/patients/{patientId}/emergency-contacts")
public class ContactUrgenceController {

    private final ContactUrgenceService contactUrgenceService;

    public ContactUrgenceController(ContactUrgenceService contactUrgenceService) {
        this.contactUrgenceService = contactUrgenceService;
    }

    // GET /api/patients/1/emergency-contacts -> 200 ou 404
    @GetMapping
    public List<ContactUrgenceResponse> findAll(@PathVariable("patientId") Long patientId) {
        return contactUrgenceService.findAll(patientId);
    }

    // GET /api/patients/1/emergency-contacts/3 -> 200 ou 404
    @GetMapping("/{contactId}")
    public ContactUrgenceResponse findOne(@PathVariable("patientId") Long patientId,
                                          @PathVariable("contactId") Long contactId) {
        return contactUrgenceService.findOne(patientId, contactId);
    }

    // POST /api/patients/1/emergency-contacts -> 201, 400 ou 404
    @PostMapping
    public ResponseEntity<ContactUrgenceResponse> create(@PathVariable("patientId") Long patientId,
                                                         @Valid @RequestBody ContactUrgenceRequest request) {
        ContactUrgenceResponse created = contactUrgenceService.create(patientId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    // PUT /api/patients/1/emergency-contacts/3 -> 200, 400 ou 404
    @PutMapping("/{contactId}")
    public ContactUrgenceResponse update(@PathVariable("patientId") Long patientId,
                                         @PathVariable("contactId") Long contactId,
                                         @Valid @RequestBody ContactUrgenceRequest request) {
        return contactUrgenceService.update(patientId, contactId, request);
    }

    // DELETE /api/patients/1/emergency-contacts/3 -> 204 ou 404
    @DeleteMapping("/{contactId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("patientId") Long patientId,
                       @PathVariable("contactId") Long contactId) {
        contactUrgenceService.delete(patientId, contactId);
    }
}
