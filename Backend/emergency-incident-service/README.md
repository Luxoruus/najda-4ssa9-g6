# Emergency (Incident) Service — Najda

Responsable : **Khouloud Sagar** · Port : **8083** · Base : **PostgreSQL** `najda_incident` (port **5432**)

Ce service transforme une détection de Health Monitoring en intervention, puis suit cette intervention jusqu'à sa clôture.

1. Il reçoit `FallDetected`, `VitalSignAbnormal` ou `SosTriggered` et crée une **alerte en attente**. La personne a **30 s** pour répondre « je vais bien ». Un SOS est confirmé tout de suite.
2. Sans annulation, ou dès que l'opérateur confirme, il crée l'**incident**, récupère le dossier médical auprès de Patient (OpenFeign) et publie **`IncidentCreated`**.
3. Il ne choisit ni l'ambulance ni l'hôpital : c'est Ambulance & Dispatch qui le fait. Le service fait avancer l'incident à partir des événements de Dispatch.

## Cycle de vie

`OPEN → DISPATCHED → ON_SITE → TRANSPORTING → AT_HOSPITAL → CLOSED`
+ `WAITING_AMBULANCE` (aucune ambulance après 60 s ou `NoAmbulanceAvailable`) et `CANCELLED` (fausse alerte).
Une transition interdite renvoie **409 Conflict**.

## Lancer le service

```bash
# Base PostgreSQL (Ambulance & Dispatch utilise déjà le port 5433)
docker run -d --name incident-postgres -e POSTGRES_DB=najda_incident \
  -e POSTGRES_USER=najda -e POSTGRES_PASSWORD=najda -p 5432:5432 postgres:16

# RabbitMQ (si pas déjà lancé)
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
```

Puis lancer `eureka-server`, et ce service avec `mvn spring-boot:run` ou la configuration IntelliJ **Incident-PostgreSQL**.
Pour tester sans Docker : configuration **Incident-H2** (profil `h2`, base en mémoire).

| Lien | URL |
|---|---|
| Swagger | http://localhost:8083/swagger-ui.html |
| Santé | http://localhost:8083/actuator/health |
| Eureka | http://localhost:8761 → `EMERGENCY-INCIDENT-SERVICE` |

## API REST

| Méthode | URI | Description | Codes |
|---|---|---|---|
| GET | `/api/v1/alerts` | Alertes en attente | 200 |
| GET | `/api/v1/alerts/{id}` | Détail d'une alerte | 200, 404 |
| POST | `/api/v1/alerts/{id}/confirm` | Confirmer une alerte (opérateur) | 201, 404, 409 |
| POST | `/api/v1/alerts/{id}/cancel` | Annuler une fausse alerte | 200, 404, 409 |
| POST | `/api/v1/incidents` | Créer un incident manuellement | 201, 400, 409 |
| GET | `/api/v1/incidents` | Lister les incidents | 200 |
| GET | `/api/v1/incidents/{id}` | Fiche, avec la position de l'ambulance | 200, 404 |
| PATCH | `/api/v1/incidents/{id}/priority` | Modifier la priorité | 200, 400, 404, 409 |
| POST | `/api/v1/incidents/{id}/cancel` | Annuler l'intervention | 200, 404, 409 |
| POST | `/api/v1/incidents/{id}/close` | Clôturer | 200, 404, 409 |
| GET | `/api/v1/incidents/{id}/history` | Historique des statuts | 200, 404 |

## Communication

**Synchrone (OpenFeign + Resilience4j)**

| Service appelé | Endpoint | Si le service ne répond pas |
|---|---|---|
| patient-service | `GET /api/patients/{id}/medical-record` | Incident créé quand même, dossier « non disponible » |
| live-tracking-service | `GET /api/v1/tracking/ambulances/{id}/location` | Fiche affichée sans position en direct |

**Asynchrone (RabbitMQ)**

| Exchange | Routing keys | Sens |
|---|---|---|
| `monitoring.events` | `monitoring.fall.detected`, `monitoring.vitals.abnormal`, `monitoring.sos.triggered` | consommé |
| `dispatch.events` | `dispatch.*` (AmbulanceAssigned, NoAmbulanceAvailable, AmbulanceOnSite, PatientTransportStarted, PatientDelivered…) | consommé |
| `tracking.events` | `tracking.eta.updated` (EtaUpdated) | consommé |
| `incident.events` | `incident.created`, `incident.cancelled`, `incident.closed` | **publié** |

Message `incident.created` (lu par Dispatch comme `IncidentCreatedEvent`) :

```json
{ "eventId": "3f0c…", "eventType": "IncidentCreated", "incidentId": 12, "patientId": 1,
  "latitude": 36.8065, "longitude": 10.1815, "address": null,
  "severity": "CRITICAL", "requiredType": "MEDICALIZED", "requiredSpecialty": "TRAUMA",
  "reason": "Chute détectée", "occurredAt": "2026-12-05T16:00:00Z" }
```

`incident.cancelled` et `incident.closed` contiennent `eventId`, `eventType`, `incidentId`, `patientId`, `reason` et `occurredAt` (lus par Dispatch et Live Tracking).

## Fiabilité

- **Outbox** : chaque événement est enregistré dans la même transaction que l'incident, puis publié. Rien n'est perdu si RabbitMQ est arrêté.
- **Idempotence** : un événement reçu deux fois (même `eventId`) n'est traité qu'une fois.
- **Un seul incident actif par patient** (index unique partiel PostgreSQL) : une nouvelle alerte est fusionnée avec l'incident en cours.

## Sécurité (Keycloak)

Le service vérifie le jeton JWT transmis par la Gateway (realm `najda`) et contrôle les rôles (`SecurityConfig`) :

| Action | Rôles |
|---|---|
| Consulter incidents, historique, alertes (`GET`) | OPERATOR, PARAMEDIC, HOSPITAL, ADMIN |
| Répondre « je vais bien » (`POST /api/v1/alerts/{id}/cancel`) | ELDER et FAMILY (leur patient seulement), OPERATOR, ADMIN |
| Créer, confirmer, changer la priorité, annuler, clôturer | OPERATOR, ADMIN |

- Une famille ou une personne âgée est limitée au patient de son compte (claim `patient_id`) : sinon **403**.
- L'historique enregistre le nom de l'utilisateur connecté (ex. `operateur`) ; `SYSTEM` pour les actions automatiques.
- Les événements RabbitMQ ne passent pas par HTTP et ne sont pas concernés.
- Sans Keycloak : `najda.security.enabled=false` (déjà le cas avec le profil `h2`).
- **Compte de service** `najda-incident-service` (flux *client credentials*, rôle OPERATOR) : son jeton est envoyé à Patient Service pour lire le dossier médical, même quand l'incident vient d'un événement RabbitMQ sans utilisateur connecté. Si Keycloak ne répond pas, l'appel part sans jeton et le fallback garde l'incident (dossier « indisponible »).

## Tester sans les autres services

RabbitMQ Management (http://localhost:15672, guest/guest) → Exchanges → `monitoring.events` → *Publish message* :
- Routing key : `monitoring.fall.detected`
- Properties : `content_type = application/json`
- Payload : `{"eventId":"test-1","eventType":"FallDetected","patientId":1,"severity":"CRITICAL","latitude":36.8065,"longitude":10.1815}`

`GET /api/v1/alerts` montre l'alerte. 30 s plus tard, `GET /api/v1/incidents` montre l'incident `OPEN` et le message `IncidentCreated` part sur `incident.events`.

## Collection Postman

Fichier : [`postman/Incident_Service.postman_collection.json`](postman/Incident_Service.postman_collection.json) (format v2.1).

Les requêtes passent par la Gateway (`http://localhost:8080`) avec un jeton Keycloak. Toute la plateforme doit être lancée : `docker compose --profile apps up -d` depuis `Backend/`.

Lancer les 14 requêtes dans l'ordre : la première récupère le jeton, la troisième garde le numéro de l'incident pour les suivantes.

| Requêtes | Ce qui est vérifié | Code attendu |
|---|---|---|
| 01, 13 | Jeton de l'opérateur, puis de la famille | 200 |
| 02 | Appel sans jeton | 401 |
| 03 | Créer un incident pour le patient 3 | 201 |
| 04 | Deuxième incident pour le même patient | 409 |
| 05 | Motif absent | 400 |
| 06, 08, 11 | Fiche, liste, historique | 200 |
| 07 | Incident inconnu | 404 |
| 09 | Modifier la priorité | 200 |
| 10 | Clôturer un incident pas encore terminé | 409 |
| 12 | Annuler l'incident | 200 |
| 14 | La famille demande la liste des incidents | 403 |

La requête 12 annule l'incident créé : la collection peut donc être relancée depuis le début.

## Captures

Les captures se trouvent dans [`Documentation/Captures/emergency-incident-service/`](../../Documentation/Captures/emergency-incident-service/).

### Incident créé automatiquement après une chute

![Supervision des incidents](../../Documentation/Captures/emergency-incident-service/frontend-01-incidents.png)

### Création manuelle d'un incident

![Nouvel incident](../../Documentation/Captures/emergency-incident-service/frontend-02-nouvel-incident.png)
