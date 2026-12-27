package com.najda.healthmonitoring.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Seuils vitaux personnalisés : un seul document par personne (id = patientId) */
@Document(collection = "vital_thresholds")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VitalThreshold {

    @Id
    private Long patientId;

    private Integer minHeartRate;

    private Integer maxHeartRate;

    private Integer minSpo2;

    private Double minTemperature;

    private Double maxTemperature;

    private Instant updatedAt;
}
