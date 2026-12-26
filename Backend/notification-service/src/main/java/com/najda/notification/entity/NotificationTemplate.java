package com.najda.notification.entity;

import com.najda.notification.entity.enums.Channel;
import com.najda.notification.entity.enums.RecipientRole;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Modele de message : pour un type d'evenement, qui prevenir, par quel canal, avec quel texte.
 * Les variables entre accolades ({incidentId}, {eta}, {hospitalName}...) sont remplacees par les
 * valeurs de l'evenement.
 */
@Data
@NoArgsConstructor
@Document(collection = "notification_templates")
@CompoundIndex(name = "uk_template", def = "{'eventType': 1, 'recipientRole': 1, 'channel': 1}", unique = true)
public class NotificationTemplate {

    @Id
    private String id;
    private String eventType;
    private RecipientRole recipientRole;
    private Channel channel;
    private String title;
    private String content;
    private boolean active = true;

    public NotificationTemplate(String eventType, RecipientRole role, Channel channel, String title, String content) {
        this.eventType = eventType;
        this.recipientRole = role;
        this.channel = channel;
        this.title = title;
        this.content = content;
    }
}
