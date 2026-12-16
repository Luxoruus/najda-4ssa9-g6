# hospital-service

Microservice de gestion des hôpitaux du projet Najda.

## Rôle

Le service gère, pour chaque hôpital partenaire :

- les informations de l'hôpital (nom, adresse, téléphone, coordonnées GPS, service d'urgences) ;
- la recherche de l'hôpital avec urgences le plus proche d'un point GPS (formule de Haversine) ;
- la disponibilité des lits par spécialité ;
- l'état des équipements médicaux ;
- le tableau des arrivées d'urgence attendues.

| Élément | Valeur |
|---|---|
| Port | `8084` |
| Nom Eureka | `hospital-service` |
| Base de données | MySQL, base `hospital_db` |

## Stack

- Java 17, Maven (wrapper `mvnw`)
- Spring Boot 4.1.2 (Web MVC, Validation)
- Spring Data JPA / Hibernate
- MySQL (`mysql-connector-j`)
- Spring Cloud Netflix Eureka Client
- Spring Boot Actuator
- springdoc-openapi 3.1.1 (Swagger UI)
- Lombok

## Lancer en local

Prérequis : Java 17 et un serveur MySQL accessible.

La connexion à la base peut être définie par variables d'environnement, qui remplacent les valeurs de `application.properties` :

| Variable | Valeur par défaut |
|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://localhost:3307/hospital_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` |
| `SPRING_DATASOURCE_USERNAME` | `root` |
| `SPRING_DATASOURCE_PASSWORD` | `root` |

La base `hospital_db` est créée si elle n'existe pas, et les tables sont créées ou mises à jour au démarrage (`ddl-auto=update`).

Le service tente de s'enregistrer auprès d'Eureka sur `http://localhost:8761/eureka`. S'il n'y a pas de serveur Eureka, il démarre quand même : seuls des messages d'erreur de connexion apparaissent dans les logs.

```bash
./mvnw spring-boot:run
```

Sous Windows : `mvnw.cmd spring-boot:run`.

| Outil | URL |
|---|---|
| Swagger UI | http://localhost:8084/swagger-ui.html |
| Santé (Actuator) | http://localhost:8084/actuator/health |
| Infos (Actuator) | http://localhost:8084/actuator/info |

## Endpoints

Toutes les routes commencent par `/api/hospitals`. Les erreurs sont renvoyées dans un format JSON commun : `timestamp`, `status`, `error`, `message`, `path`, `errors`. Le champ `errors` donne le détail par champ pour les erreurs de validation.

Toute route qui accède à la base peut aussi renvoyer `503` si MySQL est injoignable.

### Hôpitaux

| Méthode | URL | Description | Codes |
|---|---|---|---|
| GET | `/api/hospitals` | Liste des hôpitaux | 200 |
| GET | `/api/hospitals/nearest?lat=&lng=&specialty=` | Hôpital avec urgences le plus proche, avec la distance en km (`distanceKm`). `specialty` est facultatif | 200, 400, 404 |
| GET | `/api/hospitals/{id}` | Détail d'un hôpital | 200, 400, 404 |
| POST | `/api/hospitals` | Création d'un hôpital (en-tête `Location` renvoyé) | 201, 400 |
| PUT | `/api/hospitals/{id}` | Modification complète d'un hôpital | 200, 400, 404 |
| DELETE | `/api/hospitals/{id}` | Suppression d'un hôpital, avec ses lits, ses équipements et ses arrivées | 204, 404 |

Corps de POST et PUT : `name` (obligatoire), `address`, `phone`, `latitude` (obligatoire, entre -90 et 90), `longitude` (obligatoire, entre -180 et 180), `emergencyService`. Le champ `emergencyService` doit être présent dans le JSON ; s'il manque, la requête est refusée avec un 400.

Pour `/nearest`, le code 400 correspond à `lat` ou `lng` manquant, non numérique ou hors limites, et le code 404 à l'absence d'hôpital avec urgences.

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
- Aucune règle de transition entre états n'est imposée.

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

Ces tests utilisent JUnit 5 et Mockito. Ils n'ont besoin ni de base de données ni de contexte Spring :

```bash
./mvnw test -Dtest=DistanceCalculatorTest,BedAvailabilityServiceTest,EquipmentServiceTest,HospitalServiceTest,EmergencyArrivalServiceTest
```

Le test `HospitalServiceApplicationTests` démarre le contexte Spring complet et a besoin d'une base MySQL accessible : un simple `./mvnw test` échoue sans base.

### Collection Postman

Fichier : [`postman/Hospital_Service.postman_collection.json`](postman/Hospital_Service.postman_collection.json) (format v2.1, variable `baseUrl` = `http://localhost:8084`).

Il faut l'exécuter avec le Collection Runner, dans l'ordre des dossiers, car certaines requêtes enregistrent des identifiants dans des variables de collection pour les requêtes suivantes :

1. CRUD hôpitaux (10 requêtes)
2. Nearest (5 requêtes)
3. Lits (7 requêtes)
4. Équipements (6 requêtes)
5. Arrivées (12 requêtes)

Soit 40 requêtes et 75 assertions. Les requêtes qui modifient des données travaillent sur un hôpital créé puis supprimé pendant le test, ou remettent l'état initial à la fin de leur dossier. La collection suppose que les données de départ sont présentes.

## Captures

Les captures se trouvent dans [`Documentation/Captures/hospital-service/`](../../Documentation/Captures/hospital-service/) :

1. [Refus 409 sur les lits](../../Documentation/Captures/hospital-service/02-postman-409.png)
2. [Hôpital le plus proche](../../Documentation/Captures/hospital-service/03-nearest.png)
3. [Santé Actuator](../../Documentation/Captures/hospital-service/04-actuator-health.png)
4. [Swagger UI](../../Documentation/Captures/hospital-service/05-swagger-ui.png)
5. [Tests unitaires](../../Documentation/Captures/hospital-service/06-tests-unitaires.png)
6. [Exécution complète de la collection (75 assertions)](../../Documentation/Captures/hospital-service/07-postman-arrivees.png)

## Limites connues et travaux à venir

- **RabbitMQ pas encore intégré.** Il reste à :
  - consommer les événements des services Dispatch, Live Tracking et Incident ;
  - publier `hospital.arrival.received` et `hospital.capacity.updated`.
- **Pas d'API de création des arrivées.** Les arrivées ne sont alimentées que par les données de départ en attendant les événements RabbitMQ.
- **`POST /api/hospitals/{id}/ehr` pas encore implémenté** (transfert du dossier médical).
- **Filtre `specialty` de `/api/hospitals/nearest` ignoré pour l'instant.** Le paramètre est accepté, mais la recherche porte sur tous les hôpitaux avec urgences.
- **Derniers signes vitaux et suspicion clinique.** `lastVitalSigns` et `clinicalSuspicion` restent vides tant qu'aucun événement ne les fournit. Seules les données de test en contiennent.
