package com.najda.healthmonitoring.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "devices")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Device {

    @Id
    private String id;

    @Indexed(unique = true)
    private String serialNumber;

    @Indexed
    private Long patientId;

    private DeviceType type;

    private boolean active;

    private Instant registeredAt;

    private Instant lastSeenAt;
}
