package com.najda.notification.service;

import com.najda.notification.dto.TemplateRequest;
import com.najda.notification.entity.NotificationTemplate;
import com.najda.notification.exception.ConflictException;
import com.najda.notification.exception.ResourceNotFoundException;
import com.najda.notification.repository.NotificationTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TemplateService {

    private final NotificationTemplateRepository templateRepository;

    public List<NotificationTemplate> findAll() {
        return templateRepository.findAll();
    }

    public NotificationTemplate create(TemplateRequest r) {
        if (templateRepository.existsByEventTypeAndRecipientRoleAndChannel(r.eventType(), r.recipientRole(), r.channel())) {
            throw new ConflictException("Un modele existe deja pour " + r.eventType() + " / " + r.recipientRole()
                    + " / " + r.channel());
        }
        NotificationTemplate t = new NotificationTemplate(r.eventType(), r.recipientRole(), r.channel(), r.title(), r.content());
        if (r.active() != null) {
            t.setActive(r.active());
        }
        return templateRepository.save(t);
    }

    public NotificationTemplate update(String id, TemplateRequest r) {
        NotificationTemplate t = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Modele " + id + " introuvable"));
        t.setEventType(r.eventType());
        t.setRecipientRole(r.recipientRole());
        t.setChannel(r.channel());
        t.setTitle(r.title());
        t.setContent(r.content());
        if (r.active() != null) {
            t.setActive(r.active());
        }
        return templateRepository.save(t);
    }
}
