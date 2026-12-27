# hospital-service

Microservice de gestion des hôpitaux du projet Najda.

Responsable : Farah

| Élément | Valeur |
|---|---|
| Port | `8084` |
| Base de données | MySQL, base `hospital_db` |
| Nom Eureka | `hospital-service` |

## Rôle

Le service gère, pour chaque hôpital partenaire :

- les informations de l'hôpital (nom, adresse, téléphone, coordonnées GPS, service d'urgences) ;
- la recherche de l'hôpital avec urgences le plus proche d'un point GPS (formule de Haversine) ;
- la disponibilité des lits par spécialité ;
- l'état des équipements médicaux ;
- le tableau des arrivées d'urgence attendues, alimenté par les événements RabbitMQ des autres services ;
- la réception des transmissions de dossiers médicaux avant l'arrivée du patient ;
- les derniers signes vitaux des patients attendus, lus auprès du service Health Monitoring.

## Stack

- Java 17, Maven (wrapper `mvnw`)
- Spring Boot 4.1.2 (Web MVC, Validation)
- Spring Data JPA / Hibernate
- MySQL (`mysql-connector-j`)
- Spring AMQP (RabbitMQ), messages JSON lus avec Jackson 3
- Spring Cloud Netflix Eureka Client
- Spring Cloud OpenFeign (appel REST vers Health Monitoring)
- Spring Boot Actuator
- Spring Security, OAuth2 Resource Server (jetons JWT de Keycloak)
- springdoc-openapi 3.1.1 (Swagger UI)
- Lombok

## Pourquoi MySQL

Les données du service sont relationnelles : un hôpital possède des lignes de lits par spécialité, des équipements et des arrivées d'urgence. Une base relationnelle permet d'exprimer ces liens par des clés étrangères et de garantir l'unicité, par exemple une seule ligne de lits par couple (hôpital, spécialité). Les mises à jour se font dans des transactions.

## Modèle de données

| Table | Rôle |
|---|---|
| `hospitals` | Hôpitaux : nom, adresse, téléphone, coordonnées GPS, service d'urgences |
| `specialties` | Spécialités médicales (code unique, ex. `TRAUMA`, et libellé) |
| `bed_availabilities` | Lits par hôpital et par spécialité (total, disponibles, date de mise à jour), une ligne par couple (hôpital, spécialité) |
| `equipments` | Équipements d'un hôpital (type, libellé, état `AVAILABLE`, `IN_USE` ou `OUT_OF_SERVICE`) |
| `emergency_arrivals` | Arrivées d'urgence attendues (incident, patient, ambulance, motif, ETA, statut, constantes), une ligne par couple (hôpital, incident) |
| `medical_record_transfers` | Transmissions de dossiers médicaux reçues (patient, incident, hôpital, référence du dossier, date de réception, statut `RECEIVED`), une ligne par appel |
| `processed_event` | Identifiants des événements RabbitMQ déjà traités (idempotence) |
| `outbox_event` | Événements à publier sur `hospital.events` (pattern outbox) : clé de routage, payload JSON, statut `PENDING` ou `PUBLISHED`, nombre de tentatives |

Dans `emergency_arrivals`, les champs `incidentId`, `patientId`, `dispatchId` et `ambulanceId` sont des valeurs simples, sans clé étrangère : ces données appartiennent à d'autres services.

Dans `medical_record_transfers`, `patientId`, `incidentId` et `hospitalId` sont aussi des valeurs simples, sans clé étrangère. Les transmissions sont conservées si l'hôpital est supprimé. Seule la référence du dossier est enregistrée, pas son contenu.

## Lancer en local

Prérequis :

- Java 17 ;
- un serveur MySQL accessible ;
- en option, un serveur Eureka sur le port `8761` ;
- en option, RabbitMQ sur le port `5672`, avec la console d'administration sur http://localhost:15672 (`guest` / `guest`).

Les valeurs de `application.properties` peuvent être remplacées par des variables d'environnement :

| Variable | Valeur par défaut |
|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://localhost:3307/hospital_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` |
| `SPRING_DATASOURCE_USERNAME` | `root` |
| `SPRING_DATASOURCE_PASSWORD` | `root` |
| `RABBITMQ_HOST` | `localhost` |
| `RABBITMQ_PORT` | `5672` |
| `RABBITMQ_USERNAME` | `guest` |
| `RABBITMQ_PASSWORD` | `guest` |
| `RABBITMQ_LISTENERS_ENABLED` | `true` (mettre `false` pour lancer sans RabbitMQ) |
| `OUTBOX_ENABLED` | `true` (mettre `false` pour couper le relais de publication, par exemple sans RabbitMQ) |
| `HEALTH_MONITORING_SERVICE` | `health-monitoring-service` (nom Eureka du service Health Monitoring) |
| `HEALTH_MONITORING_URL` | vide (URL directe de Health Monitoring, pour les tests locaux sans Eureka) |
| `VITALS_ENABLED` | `true` (mettre `false` pour couper la lecture des signes vitaux) |
| `VITALS_AUTH_ENABLED` | `true` (mettre `false` pour travailler sans Keycloak) |
| `NAJDA_SECURITY_ENABLED` | `true` (mettre `false` en local pour accepter les requêtes sans jeton Keycloak, voir [Sécurité](#sécurité)) |

La base `hospital_db` est créée si elle n'existe pas, et les tables sont créées ou mises à jour au démarrage (`ddl-auto=update`).

Le service s'enregistre auprès d'Eureka sur `http://localhost:8761/eureka`. Sans serveur Eureka, il démarre quand même : seuls des messages d'erreur de connexion apparaissent dans les logs.

Sans RabbitMQ, le service démarre aussi. Les files sont déclarées à la première connexion réussie, et l'état de RabbitMQ n'entre pas dans `/actuator/health`. Pour éviter les tentatives de connexion des écouteurs, mettre `RABBITMQ_LISTENERS_ENABLED=false`. Pour éviter que le relais de l'outbox retente l'envoi toutes les 2 secondes, mettre `OUTBOX_ENABLED=false` : les événements restent alors en attente dans `outbox_event`.

```bash
./mvnw spring-boot:run
```

Sous Windows : `mvnw.cmd spring-boot:run`.

## Observabilité

| Outil | URL |
|---|---|
| Santé (Actuator) | http://localhost:8084/actuator/health |
| Infos (Actuator) | http://localhost:8084/actuator/info |
| Swagger UI | http://localhost:8084/swagger-ui.html |
| Tableau de bord Eureka | http://localhost:8761 (instance `HOSPITAL-SERVICE`) |

## Accès via l'API Gateway

Le service est enregistré dans Eureka sous le nom `hospital-service`. Le Gateway (route `/api/hospitals/**` vers `lb://hospital-service`) le retrouve par ce nom, sans connaître son port. Le test a été fait en local avec Eureka et le Gateway de l'équipe. La sécurité du Gateway était désactivée pour ce test (`najda.security.enabled=false`), sans jeton Keycloak.

![Eureka : API-GATEWAY et HOSPITAL-SERVICE enregistrés (UP)](../../Documentation/Captures/hospital-service/13-eureka-gateway-hospital.png)

![GET /api/hospitals via le Gateway (port 8080)](../../Documentation/Captures/hospital-service/14-gateway-hospitals.png)

![GET /api/hospitals/nearest?lat=36.746&lng=10.228&specialty=TRAUMA via le Gateway](../../Documentation/Captures/hospital-service/15-gateway-nearest.png)

## Endpoints

Toutes les routes commencent par `/api/hospitals`. Les erreurs de l'application sont renvoyées dans un format JSON commun : `timestamp`, `status`, `error`, `message`, `path`, `errors`. Le champ `errors` donne le détail par champ pour les erreurs de validation. Les `401` et `403` renvoyés par Spring Security ne suivent pas ce format : ils ont le format par défaut de Spring, sans corps JSON.

Toute route qui accède à la base peut aussi renvoyer `503` si MySQL est injoignable.

### Hôpitaux

| Méthode | URL | Description | Codes |
|---|---|---|---|
| GET | `/api/hospitals` | Liste des hôpitaux | 200 |
| GET | `/api/hospitals/nearest?lat=&lng=&specialty=` | Hôpital avec urgences le plus proche, avec la distance en km (`distanceKm`). Avec `specialty`, seulement parmi les hôpitaux ayant des lits libres dans cette spécialité | 200, 400, 404 |
| GET | `/api/hospitals/{id}` | Détail d'un hôpital | 200, 400, 404 |
| POST | `/api/hospitals` | Création d'un hôpital (en-tête `Location` renvoyé) | 201, 400 |
| PUT | `/api/hospitals/{id}` | Modification complète d'un hôpital | 200, 400, 404 |
| DELETE | `/api/hospitals/{id}` | Suppression d'un hôpital, avec ses lits, ses équipements et ses arrivées | 204, 404 |

Corps de POST et PUT : `name` (obligatoire), `address`, `phone`, `latitude` (obligatoire, entre -90 et 90), `longitude` (obligatoire, entre -180 et 180), `emergencyService`. Le champ `emergencyService` doit être présent dans le JSON ; s'il manque, la requête est refusée avec un 400.

Règle de `/nearest` :

- sans `specialty` (absent ou vide) : l'hôpital le plus proche parmi ceux qui ont un service d'urgences ;
- avec `specialty` : l'hôpital le plus proche parmi ceux qui ont un service d'urgences **et** au moins un lit libre (`availableBeds > 0`) pour cette spécialité. Le code est insensible à la casse (`trauma` équivaut à `TRAUMA`) ;
- la distance est calculée par la formule de Haversine. Les équipements ne sont pas pris en compte.

Codes de `/nearest` :

- `200` : hôpital trouvé, avec sa distance en km (`distanceKm`) ;
- `400` : `lat` ou `lng` manquant, non numérique ou hors limites ;
- `404` : aucun hôpital ne convient. Cela couvre l'absence d'hôpital avec urgences, l'absence de lit libre pour la spécialité et un code de spécialité inconnu. Message par exemple : « Aucun hôpital avec urgences et lits libres pour la spécialité TRAUMA ».

### Lits

| Méthode | URL | Description | Codes |
|---|---|---|---|
| GET | `/api/hospitals/{id}/beds` | Lits par spécialité de l'hôpital (total et disponibles) | 200, 404 |
| PATCH | `/api/hospitals/{id}/beds` | Mise à jour des lits d'une spécialité, ou création de la ligne si elle n'existe pas | 200, 400, 404, 409 |

Corps du PATCH : `specialtyCode` (obligatoire, minuscules acceptées), `availableBeds` (obligatoire, positif ou nul), `totalBeds` (facultatif, positif ou nul, obligatoire pour créer une nouvelle ligne).

- `400` : champ manquant, valeur négative, ou `totalBeds` absent pour une nouvelle ligne.
- `404` : hôpital ou spécialité inconnu.
- `409` : `availableBeds` dépasse `totalBeds`.

### Équipements

| Méthode | URL | Description | Codes |
|---|---|---|---|
| GET | `/api/hospitals/{id}/equipment` | Équipements de l'hôpital avec leur état | 200, 404 |
| PATCH | `/api/hospitals/{id}/equipment/{equipmentId}` | Changement d'état d'un équipement | 200, 400, 404 |

Corps du PATCH : `status`, parmi `AVAILABLE`, `IN_USE` ou `OUT_OF_SERVICE` (minuscules acceptées).

- `400` : statut manquant ou inconnu, avec la liste des valeurs autorisées dans le message.
- `404` : hôpital inconnu, ou équipement absent de cet hôpital.

### Arrivées d'urgence

| Méthode | URL | Description | Codes |
|---|---|---|---|
| GET | `/api/hospitals/{id}/arrivals?status=` | Tableau des arrivées de l'hôpital, filtre `status` facultatif | 200, 400, 404 |
| PATCH | `/api/hospitals/{id}/arrivals/{arrivalId}/status` | Changement d'état d'une arrivée | 200, 400, 404 |

Statuts possibles : `ANNOUNCED`, `EN_ROUTE`, `ARRIVED` et `CANCELLED`. Les minuscules sont acceptées, dans le filtre comme dans le corps du PATCH.

- Tri : ETA croissante (arrivées sans ETA en dernier), puis date de création.
- `400` : statut manquant ou inconnu, avec la liste des valeurs autorisées dans le message.
- `404` : hôpital inconnu, ou arrivée absente de cet hôpital.
- Le PATCH manuel n'impose aucune règle de transition entre états.

### Dossiers médicaux

| Méthode | URL | Description | Codes |
|---|---|---|---|
| POST | `/api/hospitals/{id}/ehr` | Réception d'une transmission de dossier médical avant l'arrivée du patient | 201, 400, 404 |

Corps du POST : `patientId` (obligatoire), `incidentId` (obligatoire), `recordReference` (obligatoire, non vide, 255 caractères au plus : une référence au dossier, pas son contenu).

- `201` : transmission enregistrée, avec `id`, `patientId`, `incidentId`, `hospitalId`, `recordReference`, `receivedAt` et `status` (`RECEIVED`). Chaque appel crée une nouvelle ligne.
- `400` : champ manquant ou invalide.
- `404` : hôpital inconnu.

## Sécurité

Le service est un OAuth2 Resource Server (`security/SecurityConfig`), sur le modèle du service Patient. Il vérifie le jeton JWT Keycloak (realm `najda`), puis les rôles du claim `realm_access.roles`.

**La sécurité est activée par défaut** : chaque requête doit porter un jeton valide dans l'en-tête `Authorization: Bearer <jeton>`, sauf la santé, les infos et Swagger.

**Désactiver en local** : lancer le service avec la variable `NAJDA_SECURITY_ENABLED=false`. Toutes les requêtes sont alors acceptées sans jeton, et un avertissement apparaît au démarrage. Ce réglage est à utiliser pour le Runner Postman, car la collection n'envoie pas de jeton.

```bash
NAJDA_SECURITY_ENABLED=false ./mvnw spring-boot:run
```

Sous Windows (PowerShell) : `$env:NAJDA_SECURITY_ENABLED="false"; .\mvnw.cmd spring-boot:run`.

**Appel depuis Dispatch** : pour appeler `GET /api/hospitals/nearest`, Dispatch doit envoyer un jeton de service avec le rôle `PARAMEDIC`, qui est autorisé sur cette route. Sans jeton, il reçoit un `401`.

Règles quand la sécurité est activée :

| Requête | Rôles autorisés |
|---|---|
| `/actuator/health`, `/actuator/info`, Swagger | sans jeton |
| `GET /api/hospitals/**` | `OPERATOR`, `PARAMEDIC`, `HOSPITAL`, `ADMIN` |
| `PATCH` sur les lits, le statut des arrivées et le statut des équipements | `HOSPITAL`, `ADMIN` |
| `POST /api/hospitals/{id}/ehr` | `OPERATOR`, `HOSPITAL`, `ADMIN` |
| Autres écritures : création, modification et suppression d'un hôpital | `ADMIN` |
| Toute autre URL | tout utilisateur authentifié |

- Jeton absent ou invalide : `401`. Rôle insuffisant : `403`. Ces deux réponses n'ont pas de corps JSON.
- **Limite** : un utilisateur `HOSPITAL` n'est pas limité à son propre hôpital, il peut modifier les données de tous les hôpitaux.
- **Limite** : les règles ont été testées avec de faux jetons, pas encore avec le vrai realm `najda`.

## Événements consommés (RabbitMQ)

Le service crée et met à jour les arrivées d'urgence à partir des événements publiés par les autres services. Les messages sont en JSON, et les champs inutiles au service sont ignorés.

| Exchange | Queue | Routing key | Événement | Effet |
|---|---|---|---|---|
| `dispatch.events` | `hospital.dispatch.queue` | `dispatch.#` | `AmbulanceAssigned` | Crée l'arrivée en `ANNOUNCED`. En cas de réaffectation (arrivée déjà présente pour cet hôpital et cet incident), met à jour l'ambulance, la plaque, le patient et l'ETA sans changer le statut |
| `dispatch.events` | `hospital.dispatch.queue` | `dispatch.#` | `PatientTransportStarted` | Passe l'arrivée en `EN_ROUTE`, en la créant si elle n'existe pas |
| `dispatch.events` | `hospital.dispatch.queue` | `dispatch.#` | `PatientDelivered` | Passe l'arrivée en `ARRIVED`, ETA à 0 |
| `dispatch.events` | `hospital.dispatch.queue` | `dispatch.#` | `DispatchCancelled` | Passe l'arrivée en `CANCELLED` |
| `tracking.events` | `hospital.tracking.queue` | `tracking.eta.updated` | `EtaUpdated` | `etaMinutes` = arrondi supérieur de `etaSeconds / 60`, seulement si l'arrivée est `EN_ROUTE` |
| `incident.events` | `hospital.incident.queue` | `incident.cancelled`, `incident.closed` | `IncidentCancelled`, `IncidentClosed` | Passe en `CANCELLED` les arrivées `ANNOUNCED` ou `EN_ROUTE` de l'incident, tous hôpitaux confondus |

Règles de traitement :

- **Idempotence** : l'`eventId` de chaque événement traité est enregistré dans la table `processed_event`, dans la même transaction que la mise à jour. Un événement déjà traité est ignoré.
- **États finaux** : une arrivée `ARRIVED` ou `CANCELLED` ne change plus, même si un événement arrive en retard.
- **Événements ignorés** (avec un avertissement dans les logs) : hôpital inconnu, identifiants manquants (`hospitalId`, `incidentId`, ou `patientId` lors d'une création). Les types d'événements non gérés (par exemple `AmbulanceOnSite`) sont aussi ignorés.
- **Champs non fournis** : les champs absents d'un événement ne remplacent pas les valeurs déjà connues. Une arrivée créée par événement reçoit le motif « Non précisé ».
- **`ambulanceId`** : il est enregistré seulement s'il est numérique ; la plaque est conservée dans tous les cas.
- **Sens de `EN_ROUTE`** : côté Hospital, `EN_ROUTE` signifie que le patient est en route vers l'hôpital. Côté Dispatch, `EN_ROUTE` signifie que l'ambulance se rend vers le patient : ce n'est pas le même moment.

## Événements publiés (RabbitMQ)

Le service publie ses propres événements sur l'exchange topic durable `hospital.events`. Les messages sont en JSON (`content_type` `application/json`), avec des champs en camelCase, comme les événements de Dispatch.

| Exchange | Routing key | Événement | Déclencheur | Champs |
|---|---|---|---|---|
| `hospital.events` | `hospital.capacity.updated` | `CapacityUpdated` | Chaque mise à jour réussie des lits (`PATCH /api/hospitals/{id}/beds`), création de ligne comprise | `eventId`, `eventType`, `occurredAt`, `hospitalId`, `hospitalName`, `specialtyCode`, `totalBeds`, `availableBeds` |
| `hospital.events` | `hospital.arrival.received` | `ArrivalReceived` | Création d'une arrivée par un événement RabbitMQ (`AmbulanceAssigned`, ou `PatientTransportStarted` quand il crée l'arrivée) | `eventId`, `eventType`, `occurredAt`, `hospitalId`, `hospitalName`, `incidentId`, `patientId`, `dispatchId`, `ambulanceId`, `plateNumber`, `etaMinutes`, `status` |
| `hospital.events` | `hospital.ehr.received` | `EhrReceived` | Chaque transmission de dossier médical enregistrée (`POST /api/hospitals/{id}/ehr`) | `eventId`, `eventType`, `occurredAt`, `hospitalId`, `hospitalName`, `patientId`, `incidentId`, `recordReference`, `receivedAt`, `status` |

`ArrivalReceived` n'est pas publié pour une simple mise à jour d'arrivée (réaffectation, ETA, changement de statut), ni pour les données de départ, ni pour le `PATCH` manuel du statut. `eventId` est un UUID, et `occurredAt` une date ISO 8601 en UTC, comme `receivedAt` dans `EhrReceived`.

Aucune queue n'est déclarée sur `hospital.events` : aucun service ne consomme encore ces événements.

### Outbox

Les événements ne sont pas envoyés directement à RabbitMQ pendant la requête :

1. L'événement est écrit dans la table `outbox_event`, en `PENDING`, dans la même transaction que la mise à jour des lits, la création de l'arrivée ou l'enregistrement de la transmission. Si la transaction échoue, ni la modification ni l'événement ne sont enregistrés.
2. Toutes les 2 secondes, un relais lit les événements `PENDING` dans l'ordre de création, les publie sur `hospital.events`, puis les passe en `PUBLISHED` (`publishedAt` renseigné).
3. Si RabbitMQ est injoignable, l'événement reste `PENDING` et son compteur `attempts` augmente. Un seul avertissement est écrit dans les logs par passage, et l'envoi est retenté au passage suivant. La requête REST n'échoue jamais à cause de RabbitMQ.

La livraison est « au moins une fois » : si le service s'arrête entre l'envoi et le passage en `PUBLISHED`, l'événement est renvoyé. Les consommateurs doivent donc ignorer les doublons grâce à `eventId`.

### Test manuel

1. Dans la console RabbitMQ (http://localhost:15672), onglet **Queues and Streams**, créer une queue `test.hospital`.
2. Dans la page de cette queue, section **Bindings**, la lier à l'exchange `hospital.events` avec la routing key `hospital.#`.
3. Mettre à jour des lits (service lancé avec `NAJDA_SECURITY_ENABLED=false`, sinon ajouter un jeton `HOSPITAL` ou `ADMIN`) :

   ```bash
   curl -X PATCH http://localhost:8084/api/hospitals/1/beds \
     -H "Content-Type: application/json" \
     -d '{"specialtyCode":"TRAUMA","availableBeds":7}'
   ```

4. Après 2 secondes au plus, dans la queue `test.hospital`, section **Get messages**, lire le message : routing key `hospital.capacity.updated`, payload `CapacityUpdated` avec `hospitalId` 1, `specialtyCode` `TRAUMA` et `availableBeds` 7.
5. Remettre l'état initial avec `{"specialtyCode":"TRAUMA","availableBeds":8}`, puis supprimer la queue `test.hospital`.

## Signes vitaux (appel Feign vers Health Monitoring)

Une tâche planifiée lit la dernière mesure de chaque patient attendu, avec un client OpenFeign :

```
GET /api/v1/measurements/latest?patientId={patientId}
```

- **Arrivées concernées** : `ANNOUNCED` et `EN_ROUTE`, tous hôpitaux confondus. Les arrivées `ARRIVED` et `CANCELLED` ne sont pas interrogées.
- **Fréquence** : 30 secondes entre la fin d'un passage et le début du suivant (`hospital.vitals.fixed-delay-ms`, en millisecondes, 30000 par défaut).
- **Résultat** : si la mesure contient un pouls (`heartRate`) et une SpO2 (`spo2`), `lastVitalSigns` est mis à jour au format `Pouls 128, SpO2 89 %`. `clinicalSuspicion` n'est jamais modifié.
- **Écriture ciblée** : seuls `lastVitalSigns` et `updatedAt` sont écrits, et seulement si l'arrivée est toujours `ANNOUNCED` ou `EN_ROUTE`. Un changement de statut reçu pendant l'appel n'est donc pas écrasé.

Variables d'environnement :

| Variable | Valeur par défaut | Rôle |
|---|---|---|
| `HEALTH_MONITORING_SERVICE` | `health-monitoring-service` | Nom du service dans Eureka |
| `HEALTH_MONITORING_URL` | vide | URL directe, par exemple `http://localhost:8082`. Si elle est renseignée, Eureka n'est pas utilisé pour cet appel |
| `VITALS_ENABLED` | `true` | `false` désactive la tâche |

Comportement en cas d'erreur : l'ancienne valeur de `lastVitalSigns` est conservée, les autres arrivées sont traitées normalement, et un nouvel essai a lieu au passage suivant.

| Cas | Log |
|---|---|
| `404` : aucune mesure pour ce patient | Niveau `DEBUG` seulement, car c'est un cas normal |
| Service arrêté ou absent d'Eureka, timeout (connexion 1 s, lecture 2 s), réponse illisible | Un avertissement court par arrivée |
| Mesure sans pouls ou sans SpO2 | Aucun |

### Authentification auprès de Health Monitoring

Health Monitoring exige un jeton JWT et répond `401` sans jeton. Le service peut obtenir ce jeton auprès de Keycloak avec son compte de service (flux `client_credentials`), puis l'envoyer dans l'en-tête `Authorization: Bearer <jeton>`. Seul le client Feign de Health Monitoring est concerné.

Ce réglage est activé par défaut. Pour travailler sans Keycloak, lancer le service avec `VITALS_AUTH_ENABLED=false`.

| Variable | Valeur par défaut | Rôle |
|---|---|---|
| `VITALS_AUTH_ENABLED` | `true` | Interrupteur. `false` : aucun jeton demandé, aucun en-tête ajouté |
| `KEYCLOAK_TOKEN_URL` | `http://localhost:8180/realms/najda/protocol/openid-connect/token` | Adresse d'obtention du jeton |
| `HOSPITAL_CLIENT_ID` | `najda-hospital-service` | Identifiant du compte de service |
| `HOSPITAL_CLIENT_SECRET` | `najda-hospital-secret` | Secret du compte de service (valeur de développement) |

- **Réutilisation** : le jeton est gardé en mémoire et redemandé 30 secondes avant son expiration.
- **Keycloak indisponible** : un seul avertissement par panne, puis l'appel continue sans jeton. Un nouvel essai a lieu à l'appel suivant.
- **Limite** : ce réglage a été testé seulement avec un faux serveur de jetons, pas encore avec le realm `najda` de Samar.

## Données de départ

Au démarrage, chaque table n'est remplie que si elle est vide.

Hôpitaux (tous avec service d'urgences) :

| Id | Nom | Adresse | Latitude | Longitude |
|---|---|---|---|---|
| 1 | CHU Charles Nicolle | Boulevard du 9 Avril, Tunis | 36.7986 | 10.1583 |
| 2 | CHU La Rabta (Cardiologie & Urgences) | Jebbari, Tunis | 36.8033 | 10.1530 |
| 3 | CHU Mongi Slim | Sidi Daoud, La Marsa | 36.8825 | 10.3125 |
| 4 | Centre de Traumatologie et des Grands Brûlés | Ben Arous | 36.7460 | 10.2280 |

Spécialités : `TRAUMA` (Traumatologie), `CARDIOLOGY` (Cardiologie).

Lits (total / disponibles) :

| Hôpital | TRAUMA | CARDIOLOGY |
|---|---|---|
| 1 | 20 / 8 | 15 / 5 |
| 2 | 10 / 3 | 30 / 12 |
| 3 | 12 / 4 | 10 / 2 |
| 4 | 40 / 15 | - |

Équipements : un défibrillateur (`DEFIBRILLATOR`), un scanner (`SCANNER`) et un respirateur (`VENTILATOR`) par hôpital, tous `AVAILABLE` sauf le scanner de l'hôpital 2 (`OUT_OF_SERVICE`).

Arrivées d'urgence de test :

| Hôpital | Incident | Patient | Plaque | Motif | ETA (min) | Statut | Signes vitaux / suspicion |
|---|---|---|---|---|---|---|---|
| 1 | 101 | 1 | 123 TUN 4567 | Chute détectée | 8 | ANNOUNCED | - |
| 1 | 102 | 2 | - | Douleur thoracique | 15 | EN_ROUTE | FC 128, SpO2 91 % / Suspicion d'infarctus |
| 3 | 103 | 3 | - | Malaise | 5 | ARRIVED | - |

## Tests

### Tests unitaires

Ces tests utilisent JUnit 5 et Mockito. Ils n'ont besoin ni de base de données, ni de RabbitMQ, ni de Keycloak (`HealthMonitoringFeignConfigTest` et `SecurityConfigTest` démarrent seulement un petit contexte Spring) :

```bash
./mvnw test -Dtest=DistanceCalculatorTest,BedAvailabilityServiceTest,EquipmentServiceTest,HospitalServiceTest,EmergencyArrivalServiceTest,ArrivalEventHandlerTest,OutboxServiceTest,OutboxRelayTest,VitalSignsPollerTest,MedicalRecordTransferServiceTest,KeycloakTokenProviderTest,HealthMonitoringFeignConfigTest,SecurityConfigTest
```

Le test `HospitalServiceApplicationTests` démarre le contexte Spring complet et a besoin d'une base MySQL accessible : un simple `./mvnw test` échoue sans base.

### Collection Postman

Fichier : [`postman/Hospital_Service.postman_collection.json`](postman/Hospital_Service.postman_collection.json) (format v2.1, variable `baseUrl` = `http://localhost:8084`).

Le service doit être lancé avec `NAJDA_SECURITY_ENABLED=false`, car les requêtes n'envoient pas de jeton (voir [Sécurité](#sécurité)). Il faut l'exécuter avec le Collection Runner, dans l'ordre des dossiers, car certaines requêtes enregistrent des identifiants dans des variables de collection pour les requêtes suivantes :

1. CRUD hôpitaux (10 requêtes)
2. Nearest (5 requêtes)
3. Lits (7 requêtes)
4. Équipements (6 requêtes)
5. Arrivées (12 requêtes)

Soit 40 requêtes et 75 tests. Dernière exécution complète du Runner : 75 tests réussis, 0 échec, 0 erreur, 1 itération. Les requêtes qui modifient des données travaillent sur un hôpital créé puis supprimé pendant le test, ou remettent l'état initial à la fin de leur dossier. La collection suppose que les données de départ sont présentes.

### Test avec RabbitMQ

Avec RabbitMQ lancé et le service démarré (les files `hospital.*` sont alors déclarées), on peut publier un événement à la main :

1. Ouvrir la console http://localhost:15672 et se connecter avec `guest` / `guest`.
2. Onglet **Exchanges**, choisir `dispatch.events`.
3. Dans **Publish message** :
   - Routing key : `dispatch.ambulance.assigned`
   - Properties : `content_type` = `application/json`
   - Payload :

     ```json
     {"eventId":"test-1","eventType":"AmbulanceAssigned","incidentId":201,"patientId":5,"dispatchId":10,"ambulanceId":3,"plateNumber":"123 TUN 9999","hospitalId":1,"etaMinutes":7}
     ```

4. Cliquer sur **Publish message**.
5. Vérifier le résultat avec `GET http://localhost:8084/api/hospitals/1/arrivals` (sans jeton si `NAJDA_SECURITY_ENABLED=false`) : une arrivée pour l'incident 201 apparaît en `ANNOUNCED`, avec la plaque `123 TUN 9999` et une ETA de 7 minutes.

Publier une seconde fois le même message (même `eventId`) ne crée pas de doublon. Pour rejouer le test, changer l'`eventId`, ou l'`incidentId` pour obtenir une nouvelle arrivée.

## Captures

Les captures se trouvent dans [`Documentation/Captures/hospital-service/`](../../Documentation/Captures/hospital-service/).

![Exécution complète de la collection dans le Runner Postman : 75 tests réussis sur 75](../../Documentation/Captures/hospital-service/01-postman-runner.png)

![Refus 409 sur les lits](../../Documentation/Captures/hospital-service/02-postman-409.png)

![Hôpital le plus proche](../../Documentation/Captures/hospital-service/03-nearest.png)

![Santé Actuator](../../Documentation/Captures/hospital-service/04-actuator-health.png)

![Swagger UI](../../Documentation/Captures/hospital-service/05-swagger-ui.png)

![Tests unitaires](../../Documentation/Captures/hospital-service/06-tests-unitaires.png)

![Exécution complète de la collection (75 assertions)](../../Documentation/Captures/hospital-service/07-postman-arrivees.png)

![Hospital Service enregistré dans Eureka, statut UP](../../Documentation/Captures/hospital-service/08-eureka-dashboard.png)

![Arrivée créée par un événement AmbulanceAssigned publié dans RabbitMQ](../../Documentation/Captures/hospital-service/09-rabbitmq-consommation.png)

![Cycle complet : ANNOUNCED, EN_ROUTE, ETA mise à jour, ARRIVED](../../Documentation/Captures/hospital-service/10-rabbitmq-cycle-complet.png)

![Événement hospital.arrival.received publié sur hospital.events](../../Documentation/Captures/hospital-service/11-rabbitmq-publication.png)

![Message hospital.ehr.received publié sur hospital.events après un POST /ehr](../../Documentation/Captures/hospital-service/12-rabbitmq-ehr.png)

## Limites connues et travaux à venir

- **Consommation RabbitMQ** : validée avec un vrai RabbitMQ 4.4.2 en local, mais avec des messages publiés à la main. Elle n'a pas encore été testée avec les vrais services Dispatch et Live Tracking.
- L'appelant de POST /ehr n'est pas défini dans le dossier
- **Sécurité** : activée par défaut. Dispatch doit donc envoyer un jeton de service pour appeler `/nearest` (voir [Sécurité](#sécurité)). Le test via le Gateway a été fait avec la sécurité désactivée.
- **ETA envoyée par Dispatch** : le champ `etaMinutes` des événements de Dispatch contient le temps pour atteindre le patient, pas l'hôpital. Le service l'enregistre à l'affectation (`AmbulanceAssigned`), et de nouveau si `PatientTransportStarted` la contient. Une fois l'arrivée `EN_ROUTE`, elle est remplacée par l'ETA de Live Tracking dès le premier `EtaUpdated` reçu. L'ETA vers l'hôpital n'est pas publiée par Dispatch.
- **Suspicion clinique** : `clinicalSuspicion` reste vide, car aucun événement ne la fournit. Seules les données de test en contiennent.
- **Docker** : le Dockerfile du service est fourni, et le service est inclus dans le docker-compose commun de l'équipe (branche `feature/docker-compose`). Le démarrage complet avec tous les services n'a pas encore été testé.
