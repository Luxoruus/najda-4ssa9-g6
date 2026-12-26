-- Najda - Ambulance & Dispatch Service (PostgreSQL + PostGIS schema)
-- Base physique dediee sur le port 5433 (base: najda_dispatch)

CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE IF NOT EXISTS crew (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    shift_start TIMESTAMP WITH TIME ZONE,
    shift_end TIMESTAMP WITH TIME ZONE
);

CREATE TABLE IF NOT EXISTS crew_member (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    role VARCHAR(30) NOT NULL,
    phone VARCHAR(30),
    keycloak_user_id VARCHAR(100),
    crew_id BIGINT NOT NULL REFERENCES crew(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS ambulance (
    id BIGSERIAL PRIMARY KEY,
    plate_number VARCHAR(50) NOT NULL UNIQUE,
    type VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    base_name VARCHAR(120) NOT NULL,
    location geometry(Point,4326),
    last_position_at TIMESTAMP WITH TIME ZONE,
    crew_id BIGINT REFERENCES crew(id),
    version BIGINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_ambulance_location_gist ON ambulance USING GIST (location);

CREATE TABLE IF NOT EXISTS dispatch (
    id BIGSERIAL PRIMARY KEY,
    patient_id BIGINT NOT NULL,
    incident_id BIGINT,
    ambulance_id BIGINT NOT NULL REFERENCES ambulance(id),
    hospital_id BIGINT,
    hospital_name VARCHAR(150),
    hospital_lat DOUBLE PRECISION,
    hospital_lng DOUBLE PRECISION,
    status VARCHAR(30) NOT NULL,
    pickup_lat DOUBLE PRECISION NOT NULL,
    pickup_lng DOUBLE PRECISION NOT NULL,
    patient_address VARCHAR(250),
    severity VARCHAR(30) NOT NULL,
    required_type VARCHAR(30) NOT NULL,
    required_specialty VARCHAR(80),
    patient_full_name VARCHAR(150),
    patient_phone VARCHAR(40),
    patient_medical_notes VARCHAR(600),
    distance_to_patient_km DOUBLE PRECISION,
    eta_to_patient_minutes INTEGER,
    distance_to_hospital_km DOUBLE PRECISION,
    eta_to_hospital_minutes INTEGER,
    assigned_at TIMESTAMP WITH TIME ZONE NOT NULL,
    en_route_at TIMESTAMP WITH TIME ZONE,
    on_site_at TIMESTAMP WITH TIME ZONE,
    transporting_at TIMESTAMP WITH TIME ZONE,
    at_hospital_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    cancelled_at TIMESTAMP WITH TIME ZONE,
    cancel_reason VARCHAR(300)
);

CREATE INDEX IF NOT EXISTS idx_dispatch_patient_id ON dispatch(patient_id);
CREATE INDEX IF NOT EXISTS idx_dispatch_status ON dispatch(status);
