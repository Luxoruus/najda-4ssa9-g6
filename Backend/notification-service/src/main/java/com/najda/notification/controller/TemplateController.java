package com.najda.notification.controller;

import com.najda.notification.dto.TemplateRequest;
import com.najda.notification.entity.NotificationTemplate;
import com.najda.notification.service.TemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Modeles de message, sous /api/v1/notifications pour passer par la meme route de la Gateway. */
@Tag(name = "Modeles", description = "Qui prevenir, par quel canal, avec quel texte, pour chaque evenement")
@RestController
@RequestMapping("/api/v1/notifications/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService templateService;

    /** GET : 200 */
    @Operation(summary = "Lister les modeles")
    @GetMapping
    public List<NotificationTemplate> list() {
        return templateService.findAll();
    }

    /** POST : 201, 400, 409 (modele deja existant) */
    @Operation(summary = "Creer un modele (administrateur)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public NotificationTemplate create(@Valid @RequestBody TemplateRequest request) {
        return templateService.create(request);
    }

    /** PUT /{id} : 200, 400, 404, 409 */
    @Operation(summary = "Modifier un modele")
    @PutMapping("/{id}")
    public NotificationTemplate update(@PathVariable String id, @Valid @RequestBody TemplateRequest request) {
        return templateService.update(id, request);
    }
}
