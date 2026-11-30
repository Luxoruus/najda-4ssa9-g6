package com.najda.hospital_service.controller;

import com.najda.hospital_service.dto.HospitalRequest;
import com.najda.hospital_service.dto.HospitalResponse;
import com.najda.hospital_service.service.HospitalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/**
 * Points d'entrée REST du CRUD des hôpitaux.
 * Les erreurs (400, 404, 503) sont gérées par le GlobalExceptionHandler.
 */
@RestController
@RequestMapping("/api/hospitals")
@RequiredArgsConstructor
public class HospitalController {

    private final HospitalService hospitalService;

    // GET /api/hospitals -> 200
    @GetMapping
    public ResponseEntity<List<HospitalResponse>> findAll() {
        return ResponseEntity.ok(hospitalService.findAll());
    }

    // GET /api/hospitals/{id} -> 200 ou 404
    @GetMapping("/{id}")
    public ResponseEntity<HospitalResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(hospitalService.findById(id));
    }

    // POST /api/hospitals -> 201 + en-tête Location, ou 400
    @PostMapping
    public ResponseEntity<HospitalResponse> create(@Valid @RequestBody HospitalRequest request) {
        HospitalResponse created = hospitalService.create(request);

        // Construit l'URL de la ressource créée, ex : http://localhost:8084/api/hospitals/5
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();

        return ResponseEntity.created(location).body(created);
    }

    // PUT /api/hospitals/{id} -> 200, 400 ou 404
    @PutMapping("/{id}")
    public ResponseEntity<HospitalResponse> update(@PathVariable Long id,
                                                   @Valid @RequestBody HospitalRequest request) {
        return ResponseEntity.ok(hospitalService.update(id, request));
    }

    // DELETE /api/hospitals/{id} -> 204 ou 404
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        hospitalService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
