package com.najda.healthmonitoring.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "anomalies")
@CompoundIndex(name = "patient_detected", def = "{'patientId': 1, 'detectedAt': -1}")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Anomaly {

    @Id
    private String id;

    private Long patientId;

    private String deviceId;

    /** Mesure à l'origine de l'anomalie (null pour un SOS manuel) */
    private String measurementId;

    private AnomalyType type;

    private Severity severity;

    private String details;

    /** Position au moment de l'anomalie (utile pour envoyer l'ambulance) */
    private Double latitude;

    private Double longitude;

    private Instant detectedAt;

    /** PENDING_PUBLISH tant que l'événement n'a pas été envoyé à RabbitMQ */
    private PublishStatus publishStatus;
}
