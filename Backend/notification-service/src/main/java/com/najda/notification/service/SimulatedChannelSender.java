package com.najda.notification.service;

import com.najda.notification.entity.Notification;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Envoi simule pour le projet : IN_APP est simplement enregistree (lue par Angular via l'API),
 * PUSH, SMS et EMAIL sont ecrits dans les logs. Pour un vrai fournisseur (SMTP, SMS),
 * il suffit de remplacer cette classe par une autre implementation de ChannelSender.
 */
@Slf4j
@Component
public class SimulatedChannelSender implements ChannelSender {

    @Override
    public void send(Notification n) {
        switch (n.getChannel()) {
            case IN_APP -> log.debug("[IN_APP] {} (patient {}) : {}", n.getRecipientRole(), n.getPatientId(), n.getTitle());
            case PUSH, SMS, EMAIL -> log.info("[{}] -> {} du patient {} : {}", n.getChannel(), n.getRecipientRole(),
                    n.getPatientId(), n.getMessage());
        }
    }
}
