package com.najda.notification.entity;

import com.najda.notification.entity.enums.Channel;
import com.najda.notification.entity.enums.DeliveryStatus;
import com.najda.notification.entity.enums.RecipientRole;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Une notification envoyee (ou a envoyer) a un destinataire, sur un canal. */
@Data
@NoArgsConstructor
@Document(collection = "notifications")
@CompoundIndex(name = "patient_role_date", def = "{'patientId': 1, 'recipientRole': 1, 'createdAt': -1}")
public class Notification {

    @Id
    private String id;

    /** Evenement d'origine (IncidentCreated, AmbulanceAssigned...). */
    @Indexed
    private String sourceEventId;
    private String eventType;

    @Indexed
    private Long incidentId;
    private Long patientId;

    private RecipientRole recipientRole;
    private Channel channel;
    private String title;
    private String message;

    private DeliveryStatus status = DeliveryStatus.PENDING;
    private int attempts;
    private boolean read;
    private String lastError;

    private Instant createdAt;
    private Instant sentAt;
}
