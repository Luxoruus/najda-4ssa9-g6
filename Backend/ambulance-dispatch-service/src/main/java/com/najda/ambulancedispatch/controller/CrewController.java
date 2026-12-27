package com.najda.ambulancedispatch.controller;

import com.najda.ambulancedispatch.dto.CrewMemberRequest;
import com.najda.ambulancedispatch.dto.CrewRequest;
import com.najda.ambulancedispatch.dto.CrewResponse;
import com.najda.ambulancedispatch.service.CrewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/crews")
@RequiredArgsConstructor
@Tag(name = "2. Crews", description = "Gestion des équipages (DRIVER, PARAMEDIC, DOCTOR) et gardes")
public class CrewController {

    private final CrewService crewService;

    @GetMapping
    @Operation(summary = "Lister et filtrer les équipages")
    public List<CrewResponse> list(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Long ambulanceId) {
        return crewService.search(active, ambulanceId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un équipage et ses membres")
    public CrewResponse getById(@PathVariable Long id) {
        return crewService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un équipage avec ses membres")
    public CrewResponse create(@Valid @RequestBody CrewRequest request) {
        return crewService.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un équipage et ses membres")
    public CrewResponse update(@PathVariable Long id, @Valid @RequestBody CrewRequest request) {
        return crewService.update(id, request);
    }

    @PatchMapping("/{id}/activation")
    @Operation(summary = "Activer ou terminer la garde d'un équipage")
    public CrewResponse setActivation(@PathVariable Long id, @RequestParam boolean active) {
        return crewService.setActivation(id, active);
    }

    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajouter un membre à un équipage")
    public CrewResponse addMember(@PathVariable Long id, @Valid @RequestBody CrewMemberRequest request) {
        return crewService.addMember(id, request);
    }

    @DeleteMapping("/{id}/members/{memberId}")
    @Operation(summary = "Retirer un membre d'un équipage")
    public CrewResponse removeMember(@PathVariable Long id, @PathVariable Long memberId) {
        return crewService.removeMember(id, memberId);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un équipage")
    public void delete(@PathVariable Long id) {
        crewService.delete(id);
    }
}
