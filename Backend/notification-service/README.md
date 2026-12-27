# Notification Service — Najda (service commun)

Port : **8087** · Base : **MongoDB** `najda_notification` (port **27019**) · Réalisé par toute l'équipe

Ce service **écoute les événements** des autres microservices et prévient les bonnes personnes : la famille, l'opérateur, l'ambulancier et l'hôpital. Il utilise quatre canaux : notification dans l'application, push, SMS ou e-mail.
Il ne décide pas **quand** alerter : il réagit uniquement aux événements.

## Événements écoutés

| Exchange | Routing keys | Exemples |
|---|---|---|
| `incident.events` | `incident.#` | IncidentCreated, IncidentCancelled, IncidentClosed |
| `dispatch.events` | `dispatch.#` | AmbulanceAssigned, NoAmbulanceAvailable, AmbulanceOnSite, PatientDelivered |
| `tracking.events` | `tracking.eta.updated` | EtaUpdated |

Chaque événement est traité **une seule fois** (son `eventId` est enregistré dans `processed_events`).

## Qui est prévenu ?

Les **modèles** (collection `notification_templates`) décident, pour chaque type d'événement, qui prévenir, par quel canal et avec quel texte. 16 modèles sont créés au premier démarrage, par exemple :

| Événement | Destinataire | Canal | Message |
|---|---|---|---|
| IncidentCreated | Opérateur | in-app | Nouvel incident #{incidentId}, priorité {severity} |
| IncidentCreated | Famille | SMS + in-app | Une alerte a été déclenchée pour votre proche |
| AmbulanceAssigned | Famille | SMS + in-app | Ambulance {plateNumber} en route, arrivée dans {eta} min |
| AmbulanceAssigned | Ambulancier | push | Nouvelle mission : incident #{incidentId} |
| AmbulanceAssigned | Hôpital | in-app | Patient {patientId} attendu aux urgences |
| NoAmbulanceAvailable | Opérateur | in-app | Affectation manuelle nécessaire |
| PatientDelivered | Famille | SMS | Votre proche est arrivé à l'hôpital {hospitalName} |
| EtaUpdated | Famille, Hôpital | in-app | Nouvelle heure d'arrivée : {eta} min |

Les variables `{…}` sont remplacées par les champs de l'événement. `{eta}` est toujours en minutes : Dispatch envoie `etaMinutes`, Live Tracking envoie `etaSeconds`.

## Envoi et nouvelles tentatives

- **In-app** : la notification est enregistrée, puis Angular la lit avec l'API.
- **Push, SMS, e-mail** : l'envoi est **simulé** (écrit dans les logs). Pour brancher un vrai fournisseur, il suffit d'écrire une autre implémentation de `ChannelSender`.
- En cas d'échec, la notification passe en `RETRYING` et l'envoi est retenté toutes les 30 s. Après 3 tentatives, elle passe en `FAILED`.

## API REST

| Méthode | URI | Description | Codes |
|---|---|---|---|
| GET | `/api/v1/notifications?patientId=&recipientRole=&unreadOnly=` | Lister les notifications | 200 |
| GET | `/api/v1/notifications/incident/{incidentId}` | Notifications d'un incident | 200 |
| GET | `/api/v1/notifications/{id}` | Consulter une notification | 200, 404 |
| PATCH | `/api/v1/notifications/{id}/read` | Marquer comme lue | 200, 404 |
| GET | `/api/v1/notifications/templates` | Lister les modèles | 200 |
| POST | `/api/v1/notifications/templates` | Créer un modèle | 201, 400, 409 |
| PUT | `/api/v1/notifications/templates/{id}` | Modifier un modèle | 200, 400, 404, 409 |

Toutes les routes passent par la Gateway : `http://localhost:8080/api/v1/notifications/...`

## Sécurité (Keycloak)

Le service vérifie le jeton JWT transmis par la Gateway (realm `najda`) et contrôle les rôles (`SecurityConfig`) :

| Action | Rôles |
|---|---|
| Lister ses notifications, en lire une, la marquer comme lue | tous les rôles humains |
| Notifications d'un incident (`/incident/{id}`) | OPERATOR, PARAMEDIC, HOSPITAL, ADMIN |
| Consulter les modèles | OPERATOR, ADMIN |
| Créer ou modifier un modèle | ADMIN |

- Une famille ou une personne âgée ne voit que les messages **FAMILY** de son patient (claim `patient_id`), même si elle demande d'autres filtres ; sinon **403**.
- Les événements RabbitMQ ne passent pas par HTTP et ne sont pas concernés.
- Sans Keycloak : `najda.security.enabled=false` dans `application.properties`.

## Lancer

```bash
docker run -d --name notification-mongo -p 27019:27017 mongo:7
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management   # si pas déjà lancé
mvn spring-boot:run
```

- Swagger : http://localhost:8087/swagger-ui.html
- Santé : http://localhost:8087/actuator/health

## Tester sans les autres services

RabbitMQ Management (http://localhost:15672) → Exchanges → `incident.events` → *Publish message* :
- Routing key : `incident.created`
- Properties : `content_type = application/json`
- Payload : `{"eventId":"test-1","eventType":"IncidentCreated","incidentId":12,"patientId":1,"severity":"CRITICAL"}`

Ensuite, `GET /api/v1/notifications/incident/12` renvoie 3 notifications : opérateur (in-app), famille (SMS) et famille (in-app).
