package com.najda.healthmonitoring.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "measurements")
@CompoundIndexes({
        // même appareil + même horodatage = mesure en double
        @CompoundIndex(name = "device_timestamp_unique", def = "{'deviceId': 1, 'timestamp': 1}", unique = true),
        // lecture de l'historique par personne et par date
        @CompoundIndex(name = "patient_timestamp", def = "{'patientId': 1, 'timestamp': -1}")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Measurement {

    @Id
    private String id;

    private String deviceId;

    private Long patientId;

    /** Moment de la mesure, donné par l'appareil */
    private Instant timestamp;

    private Integer heartRate;

    private Integer spo2;

    private Double temperature;

    /** Accélération en g (une valeur >= 3 g indique une chute probable) */
    private Double acceleration;

    private boolean fallDetected;

    private Double latitude;

    private Double longitude;

    /** Expiration automatique de la mesure après 90 jours (index TTL) */
    @Indexed(expireAfter = "90d")
    private Instant receivedAt;
}
