package com.najda.notification.service;

import com.najda.notification.entity.Notification;
import com.najda.notification.entity.NotificationTemplate;
import com.najda.notification.entity.ProcessedEvent;
import com.najda.notification.entity.enums.DeliveryStatus;
import com.najda.notification.entity.enums.RecipientRole;
import com.najda.notification.exception.ResourceNotFoundException;
import com.najda.notification.repository.NotificationRepository;
import com.najda.notification.repository.NotificationTemplateRepository;
import com.najda.notification.repository.ProcessedEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Transforme un evenement Najda en notifications.
 * Pour chaque modele actif du type d'evenement : une notification par destinataire et par canal.
 * Le service ne decide pas QUAND alerter : il reagit uniquement aux evenements.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationTemplateRepository templateRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final TemplateRenderer renderer;
    private final ChannelSender sender;

    @Value("${najda.notification.max-attempts:3}")
    private int maxAttempts;

    /** @return les notifications creees (vide si l'evenement est un doublon ou sans modele). */
    public List<Notification> handleEvent(String eventType, Map<String, Object> payload) {
        String eventId = text(payload.get("eventId"));
        if (eventId != null && processedEventRepository.existsById(eventId)) {
            log.info("Evenement {} deja traite, ignore", eventId);
            return List.of();
        }
        List<NotificationTemplate> templates = templateRepository.findByEventTypeAndActiveTrue(eventType);
        Map<String, String> values = values(payload);
        List<Notification> created = new ArrayList<>();
        for (NotificationTemplate t : templates) {
            Notification n = new Notification();
            n.setSourceEventId(eventId);
            n.setEventType(eventType);
            n.setIncidentId(toLong(payload.get("incidentId")));
            n.setPatientId(toLong(payload.get("patientId")));
            n.setRecipientRole(t.getRecipientRole());
            n.setChannel(t.getChannel());
            n.setTitle(renderer.render(t.getTitle(), values));
            n.setMessage(renderer.render(t.getContent(), values));
            n.setCreatedAt(Instant.now());
            deliver(n);
            created.add(n);
        }
        if (eventId != null) {
            processedEventRepository.save(new ProcessedEvent(eventId, eventType, Instant.now()));
        }
        if (!created.isEmpty()) {
            log.info("{} : {} notification(s) creee(s) pour l'incident {}", eventType, created.size(),
                    payload.get("incidentId"));
        }
        return created;
    }

    /** Envoie la notification ; en cas d'echec, elle sera retentee jusqu'a maxAttempts. */
    public Notification deliver(Notification n) {
        n.setAttempts(n.getAttempts() + 1);
        try {
            sender.send(n);
            n.setStatus(DeliveryStatus.SENT);
            n.setSentAt(Instant.now());
            n.setLastError(null);
        } catch (RuntimeException ex) {
            n.setStatus(n.getAttempts() >= maxAttempts ? DeliveryStatus.FAILED : DeliveryStatus.RETRYING);
            n.setLastError(ex.getMessage());
            log.warn("Echec d'envoi {} ({}/{}) : {}", n.getChannel(), n.getAttempts(), maxAttempts, ex.getMessage());
        }
        return notificationRepository.save(n);
    }

    public List<Notification> retryPending() {
        return notificationRepository
                .findByStatusInAndAttemptsLessThan(List.of(DeliveryStatus.RETRYING), maxAttempts)
                .stream().map(this::deliver).toList();
    }

    public List<Notification> find(Long patientId, RecipientRole role, boolean unreadOnly) {
        List<Notification> list;
        if (patientId != null && role != null) {
            list = notificationRepository.findByPatientIdAndRecipientRoleOrderByCreatedAtDesc(patientId, role);
        } else if (patientId != null) {
            list = notificationRepository.findByPatientIdOrderByCreatedAtDesc(patientId);
        } else if (role != null) {
            list = notificationRepository.findByRecipientRoleOrderByCreatedAtDesc(role);
        } else {
            list = notificationRepository.findAllByOrderByCreatedAtDesc();
        }
        return unreadOnly ? list.stream().filter(n -> !n.isRead()).toList() : list;
    }

    public List<Notification> findByIncident(Long incidentId) {
        return notificationRepository.findByIncidentIdOrderByCreatedAtAsc(incidentId);
    }

    public Notification get(String id) {
        return notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification " + id + " introuvable"));
    }

    public Notification markAsRead(String id) {
        Notification n = get(id);
        n.setRead(true);
        return notificationRepository.save(n);
    }

    /** Valeurs disponibles dans les modeles : tous les champs de l'evenement + {eta} en minutes. */
    private Map<String, String> values(Map<String, Object> payload) {
        Map<String, String> v = new HashMap<>();
        payload.forEach((k, val) -> v.put(k, text(val)));
        Long etaMinutes = toLong(payload.get("etaMinutes"));
        Long etaSeconds = toLong(payload.get("etaSeconds"));
        if (etaMinutes == null && etaSeconds != null) {
            etaMinutes = (etaSeconds + 59) / 60;
        }
        v.put("eta", etaMinutes == null ? null : String.valueOf(etaMinutes));
        return v;
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Long toLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return Long.valueOf(s.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
}
