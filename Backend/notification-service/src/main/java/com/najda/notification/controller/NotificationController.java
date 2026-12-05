package com.najda.notification.controller;

import com.najda.notification.entity.Notification;
import com.najda.notification.entity.enums.RecipientRole;
import com.najda.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Notifications", description = "Alertes envoyees a la famille, a l'operateur, a l'ambulancier et a l'hopital")
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /** GET /api/v1/notifications?patientId=&recipientRole=&unreadOnly= : 200 */
    @Operation(summary = "Lister les notifications (filtres facultatifs)")
    @GetMapping
    public List<Notification> list(@RequestParam(required = false) Long patientId,
                                   @RequestParam(required = false) RecipientRole recipientRole,
                                   @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return notificationService.find(patientId, recipientRole, unreadOnly);
    }

    /** GET /api/v1/notifications/incident/{incidentId} : 200 */
    @Operation(summary = "Toutes les notifications d'un incident")
    @GetMapping("/incident/{incidentId}")
    public List<Notification> byIncident(@PathVariable Long incidentId) {
        return notificationService.findByIncident(incidentId);
    }

    /** GET /api/v1/notifications/{id} : 200, 404 */
    @Operation(summary = "Consulter une notification")
    @GetMapping("/{id}")
    public Notification get(@PathVariable String id) {
        return notificationService.get(id);
    }

    /** PATCH /api/v1/notifications/{id}/read : 200, 404 */
    @Operation(summary = "Marquer une notification comme lue")
    @PatchMapping("/{id}/read")
    public Notification markAsRead(@PathVariable String id) {
        return notificationService.markAsRead(id);
    }
}
