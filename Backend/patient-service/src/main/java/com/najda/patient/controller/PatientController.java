package com.najda.patient.controller;

import com.najda.patient.dto.PatientCreateRequest;
import com.najda.patient.dto.PatientResponse;
import com.najda.patient.dto.PatientUpdateRequest;
import com.najda.patient.service.PatientService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/patients")
public class PatientController {

    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    // POST /api/patients -> 201 Created + en-tête Location: /api/patients/{id}
    @PostMapping
    public ResponseEntity<PatientResponse> create(@Valid @RequestBody PatientCreateRequest request) {
        PatientResponse created = patientService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    // GET /api/patients -> 200
    @GetMapping
    public List<PatientResponse> findAll() {
        return patientService.findAll();
    }

    // GET /api/patients/search?q=dup -> 200
    // Déclarée avant /{id} pour la lisibilité ; Spring choisit de toute façon la route la plus précise.
    @GetMapping("/search")
    public List<PatientResponse> search(@RequestParam("q") String q) {
        return patientService.search(q);
    }

    // GET /api/patients/5 -> 200 ou 404
    @GetMapping("/{id}")
    public PatientResponse findById(@PathVariable("id") Long id) {
        return patientService.findById(id);
    }

    // PUT /api/patients/5 -> 200, 400 ou 404
    @PutMapping("/{id}")
    public PatientResponse update(@PathVariable("id") Long id,
                                  @Valid @RequestBody PatientUpdateRequest request) {
        return patientService.update(id, request);
    }

    // DELETE /api/patients/5 -> 204 ou 404
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        patientService.delete(id);
    }
}
