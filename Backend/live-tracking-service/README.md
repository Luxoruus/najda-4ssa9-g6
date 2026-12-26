# Live Tracking Service — Najda

Real-time geospatial engine for the **Najda** platform (port `8086`, MongoDB `tracking_db`).
Handles live ambulance/patient GPS tracking, MongoDB `2dsphere` proximity queries, OSRM/Haversine route & ETA estimation, geofenced arrival detection, RabbitMQ event publishing/consumption, and live coordinate streaming over **Spring WebSocket**.

- **Owner:** Mohamed Dhia Jaziri
- **Stack:** Spring Boot `4.1.2`, Spring Cloud `2025.1.4`, Java `17`, MongoDB `7`, RabbitMQ, Spring WebSocket, Springdoc OpenAPI `3.1.1`

## Infrastructure Ports (Local Dev)

| Component | Port | Notes |
| :--- | :--- | :--- |
| Live Tracking Service | `8086` | HTTP REST + WebSocket + Actuator |
| MongoDB (`tracking_db`) | `27018` -> `27017` | Mapped to `27018` on host to avoid conflict with Health Monitoring (`27017`) |
| RabbitMQ | `5672` / `15672` | AMQP + Management UI |
| Eureka Server | `8761` | Service registration & health checks |

## REST & WebSocket Endpoints

| Method | URI | Description | Status Codes |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/tracking/ambulances/{ambulanceId}/location` | Instant location & active mission telemetry (OpenFeign contract for Incident Service) | `200`, `404` |
| `PUT` | `/api/v1/tracking/ambulances/{ambulanceId}/location` | Ingest live ambulance GPS coordinates (updates ETA, geofence, WS, RabbitMQ) | `200`, `400` |
| `GET` | `/api/v1/tracking/ambulances/nearest?latitude=&longitude=&radius=&limit=` | Nearest ambulances within radius (meters) via MongoDB `$geoNear` | `200`, `400` |
| `POST` | `/api/v1/tracking/routes/calculate` | Calculate driving route & ETA (OSRM with Haversine fallback) | `200`, `400` |
| `GET` | `/api/v1/tracking/patients/{patientId}/location` | Last known patient location | `200`, `404` |
| `PUT` | `/api/v1/tracking/patients/{patientId}/location` | Ingest live patient GPS coordinates | `200`, `400` |
| `POST` | `/api/v1/tracking/simulator/start` | Dev helper: animate an ambulance along a calculated route | `200`, `400` |
| `POST` | `/api/v1/tracking/simulator/stop/{ambulanceId}` | Dev helper: stop active simulation | `200` |
| `WS` | `/ws/v1/tracking/live/{entityId}` | Live JSON telemetry stream (`{ambulanceId}`, `{patientId}`, `{incidentId}`, or `all`) | — |

The location response and the WebSocket message also carry `targetType` (`PATIENT`/`HOSPITAL`), `destinationLatitude`, `destinationLongitude` and `arrivalNotified` (all `null` when not applicable). On the WebSocket, `arrived` is true only on the arrival message, while `arrivalNotified` stays true until the next leg or mission.

`simulator/start` accepts an optional `targetType`. When omitted, an active mission keeps its leg and a new one starts on `PATIENT`. The simulator drives the real mission state, so it publishes the same events for an ambulance that has an active dispatch.

- **Swagger UI:** `http://localhost:8086/swagger-ui.html`
- **Actuator Health:** `http://localhost:8086/actuator/health`

## RabbitMQ Contracts

### Published (Exchange: `tracking.events`, type `topic`)
All outbound events share the team envelope (`eventId`, `eventType`, `occurredAt`):
- `tracking.ambulance.location.updated` -> `PositionUpdated` (`ambulanceId`, `incidentId`, `dispatchId`, `latitude`, `longitude`, `speed`, `heading`)
- `tracking.eta.updated` -> `EtaUpdated` (`ambulanceId`, `incidentId`, `dispatchId`, `hospitalId`, `etaSeconds`, `estimatedArrivalTime`)
- `tracking.ambulance.arrived` -> `AmbulanceArrived` (`ambulanceId`, `incidentId`, `dispatchId`, `destinationId`, `targetType` = `PATIENT`/`HOSPITAL`, `latitude`, `longitude`)

### Consumed (Idempotent via `processed_events` TTL collection)
- Exchange `dispatch.events`:
    - `dispatch.ambulance.assigned` -> `AmbulanceAssigned` (starts mission tracking & calculates initial route/ETA)
    - `dispatch.transport.started` -> `PatientTransportStarted` (retargets to the hospital, recalculates ETA, publishes `EtaUpdated`)
    - `dispatch.completed`, `dispatch.cancelled` -> stops mission tracking
- Exchange `incident.events`:
    - `incident.cancelled`, `incident.closed` -> stops mission tracking

## Run Locally

```bash
# 1. Start MongoDB (port 27018) and RabbitMQ
docker run -d --name najda-tracking-mongo -p 27018:27017 -v najda-tracking-mongo-data:/data/db mongo:7
docker run -d --name najda-rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management

# 2. Start Eureka Server (Backend/eureka-server on port 8761)
# 3. Run Live Tracking Service
mvn spring-boot:run