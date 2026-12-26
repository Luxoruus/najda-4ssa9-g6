-- Un seul incident actif par patient (JPA ne sait pas creer d'index partiel).
-- Execute apres Hibernate grace a spring.jpa.defer-datasource-initialization=true.
CREATE UNIQUE INDEX IF NOT EXISTS uk_incident_one_active_per_patient
    ON incident (patient_id)
    WHERE status NOT IN ('CLOSED', 'CANCELLED');
