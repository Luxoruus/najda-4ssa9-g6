# Health Monitoring Service

**Responsable :** Samar Zeidi · **Port :** 8082 · **Base :** MongoDB · **Nom dans Eureka :** `HEALTH-MONITORING-SERVICE`

Ce microservice reçoit les mesures des montres, capteurs ou du simulateur (fréquence cardiaque, SpO2, température, accélération, indicateur de chute, position GPS), gère les appareils et les seuils vitaux de chaque personne, détecte les anomalies et publie les événements correspondants sur RabbitMQ. Il ne gère pas l'incident qui suit (rôle du service Incident).

## Technologies

Spring Boot 4.1.2 · Spring Data MongoDB · Spring AMQP (RabbitMQ) · Eureka Client · Spring Boot Actuator · springdoc-openapi (Swagger) · Lombok · Docker

## Pourquoi MongoDB

Écritures continues et volumineuses, format variable selon le capteur, lecture par personne et par date sans jointure, et expiration automatique des mesures après 90 jours grâce à un index TTL.

## Modèle de données

| Collection | Contenu |
|---|---|
| `devices` | Appareil (numéro de série unique, `patientId`, type `SMARTWATCH` / `SENSOR` / `SIMULATOR`, actif ou non) |
| `measurements` | Mesure (pouls, SpO2, température, accélération, chute, GPS) — index unique appareil + horodatage, TTL 90 jours |
| `vital_thresholds` | Seuils vitaux personnalisés, un document par patient |
| `anomalies` | Anomalie détectée (`FALL`, `VITAL_SIGN`, `SOS`), gravité, statut de publication (`PENDING_PUBLISH` / `PUBLISHED`) |

Le patient appartient au **Patient Service** : ce service ne conserve que son identifiant (`patientId`), sans base partagée.

## API REST

Documentation interactive : **http://localhost:8082/swagger-ui.html**

| Méthode | URI | Description | Codes |
|---|---|---|---|
| POST | `/api/v1/devices` | Enregistrer un appareil | 201, 400, 409 |
| GET | `/api/v1/devices?patientId=` | Lister les appareils | 200 |
| GET · PUT · DELETE | `/api/v1/devices/{id}` | Consulter, modifier, supprimer | 200, 204, 404, 409 |
| PATCH | `/api/v1/devices/{id}/status` | Activer / désactiver | 200, 400, 404 |
| POST | `/api/v1/measurements` | Envoyer une mesure (analysée à l'arrivée) | 201, 200 (doublon), 400, 404 |
| GET | `/api/v1/measurements?patientId=&from=&to=` | Historique (24 h par défaut) | 200, 400 |
| GET | `/api/v1/measurements/latest?patientId=` | Dernière mesure | 200, 404 |
| GET · DELETE | `/api/v1/measurements/{id}` | Consulter, supprimer | 200, 204, 404 |
| PUT | `/api/v1/thresholds/{patientId}` | Créer ou remplacer les seuils | 201, 200, 400 |
| GET · DELETE | `/api/v1/thresholds/{patientId}` | Consulter, supprimer | 200, 204, 404 |
| GET | `/api/v1/anomalies?patientId=` | Lister les anomalies | 200 |
| GET | `/api/v1/anomalies/{id}` | Consulter une anomalie | 200, 404 |
| POST | `/api/v1/sos` | Déclencher un SOS manuel | 202, 400, 404 |

Erreurs gérées par un `GlobalExceptionHandler` : 400 (données invalides), 404 (introuvable), 409 (conflit), 503 (MongoDB indisponible).

## Règles de détection

- **Chute** : indicateur de chute ou accélération ≥ 3 g → anomalie `FALL` `CRITICAL` immédiate.
- **Signe vital** : valeur hors des seuils du patient (seuils par défaut sinon) sur **3 mesures consécutives** → anomalie `VITAL_SIGN`.
- **Anti-répétition** : même patient et même type → pas de nouvelle anomalie pendant 5 minutes, sauf si la gravité augmente.
- **Doublon** : même appareil et même horodatage → mesure ignorée (envoi idempotent).

## Événements publiés (RabbitMQ)

Exchange `monitoring.events` (type topic) :

| Événement | Routing key | Consommateur |
|---|---|---|
| `FallDetected` | `monitoring.fall.detected` | Incident |
| `VitalSignAbnormal` | `monitoring.vitals.abnormal` | Incident |
| `SosTriggered` | `monitoring.sos.triggered` | Incident |

Chaque événement porte un `eventId` stable (id de l'anomalie) pour permettre aux consommateurs d'ignorer les doublons.
**Résilience :** si RabbitMQ est indisponible, l'anomalie reste en `PENDING_PUBLISH` et une tâche planifiée la republie toutes les 30 secondes.

## Observabilité (Spring Boot Actuator)

- Endpoints exposés : `/actuator/health`, `/actuator/info`, `/actuator/metrics`
- `eureka.client.healthcheck.enabled=true` : si MongoDB tombe, l'instance passe **DOWN** dans Eureka.
- `PendingEventsHealthIndicator` (personnalisé) : nombre d'anomalies en attente de publication.
- La santé RabbitMQ est volontairement exclue (`management.health.rabbit.enabled=false`) : une panne du broker ne doit pas retirer le service d'Eureka, puisque les anomalies sont republiées plus tard.

## Lancement

1. MongoDB et RabbitMQ :
   ```
   docker run -d --name mongo -p 27017:27017 mongo
   docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:management
   ```
2. Lancer `Backend/eureka-server` (port 8761).
3. Lancer `HealthMonitoringServiceApplication` (port 8082).

Image Docker : `docker build -t najda/health-monitoring-service .`

## Captures

### Service enregistré dans Eureka
![Dashboard Eureka](../../Documentation/Captures/health-monitoring/01-eureka-dashboard.png)

### Documentation Swagger
![Swagger UI](../../Documentation/Captures/health-monitoring/02-swagger-ui.png)

### /actuator/health
![Actuator health](../../Documentation/Captures/health-monitoring/03-actuator-health.png)

### Tests Postman

Création d'un appareil — **201 Created**
![Créer un appareil](../../Documentation/Captures/health-monitoring/04-postman-creer-appareil.png)

Envoi d'une mesure avec une accélération de 3,5 g — **201 Created**
![Envoyer une mesure](../../Documentation/Captures/health-monitoring/05-postman-envoyer-mesure.png)

Anomalie `FALL` `CRITICAL` détectée et publiée sur RabbitMQ (`PUBLISHED`)
![Anomalie publiée](../../Documentation/Captures/health-monitoring/06-postman-anomalie-publiee.png)

Registre Eureka (`GET /eureka/apps`) — instance `UP`
![Registre Eureka](../../Documentation/Captures/health-monitoring/07-postman-registre-eureka.png)
