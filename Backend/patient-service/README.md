# Patient Service

**Responsable :** Nour Sghari · **Port :** 8081 · **Base :** MySQL · **Nom dans Eureka :** `PATIENT-SERVICE`

Ce microservice est le référentiel des personnes suivies par Najda : comptes utilisateurs, fiche d'identité du patient, dossier médical et contacts d'urgence. Les autres services ne conservent que l'identifiant du patient (`patientId`) et interrogent ce service par son API, sans base partagée.

## Technologies

Spring Boot 4.1.2 · Spring Data JPA (Hibernate) · MySQL · Bean Validation · Eureka Client · Spring Boot Actuator · springdoc-openapi (Swagger) · Spring Security OAuth2 Resource Server (jetons Keycloak) · BCrypt (spring-security-crypto) · Docker

## Pourquoi MySQL

Données structurées et liées entre elles (compte → fiche → dossier médical), contrainte d'unicité sur l'email, peu d'écritures et besoin de cohérence transactionnelle.

## Modèle de données

| Table | Contenu |
|---|---|
| `users` | Compte commun : email unique, mot de passe haché (BCrypt), rôle `PATIENT` / `AMBULANCIER` / `AIDE`. Id auto-incrémenté. |
| `patients` | Fiche du patient : nom, prénom, date de naissance, téléphone, adresse. **Id = id du compte `User`** (fourni à la création, pas d'auto-incrément). |
| `dossiers_medicaux` | Dossier médical : groupe sanguin, allergies, antécédents, traitements. **Id = id du patient**, au plus un dossier par patient. |
| `contacts_urgence` | Proches à prévenir : nom, téléphone, lien (fils, fille, épouse…). Plusieurs par patient, clé étrangère `patient_id`. |

Règles de cohérence :

- une fiche patient ne se crée que pour un compte existant de rôle `PATIENT` (sinon 400) ;
- un compte qui possède une fiche ne peut être ni supprimé ni changer de rôle (409) ;
- supprimer une fiche patient supprime aussi son dossier médical et ses contacts d'urgence.

## API REST

Documentation interactive : **http://localhost:8081/swagger-ui.html**

| Méthode | URI | Description | Codes |
|---|---|---|---|
| POST | `/api/patients` | Créer une fiche (l'`id` est celui du compte) | 201, 400, 409 |
| GET | `/api/patients` | Lister les patients | 200 |
| GET · PUT · DELETE | `/api/patients/{id}` | Consulter, modifier, supprimer | 200, 204, 400, 404 |
| GET | `/api/patients/search?q=` | Rechercher dans le nom ou le prénom | 200, 400 |
| GET | `/api/patients/{id}/medical-record` | Consulter le dossier médical | 200, 404 |
| PUT | `/api/patients/{id}/medical-record` | Créer ou remplacer le dossier médical | 201, 200, 400, 404 |
| DELETE | `/api/patients/{id}/medical-record` | Supprimer le dossier médical | 204, 404 |
| GET · POST | `/api/patients/{id}/emergency-contacts` | Lister, ajouter un contact d'urgence | 200, 201, 400, 404 |
| GET · PUT · DELETE | `/api/patients/{id}/emergency-contacts/{contactId}` | Consulter, modifier, supprimer un contact | 200, 204, 400, 404 |
| POST | `/api/users` | Créer un compte | 201, 400, 409 |
| GET | `/api/users?role=` | Lister les comptes (filtre facultatif par rôle) | 200, 400 |
| GET · PUT · DELETE | `/api/users/{id}` | Consulter, modifier, supprimer | 200, 204, 400, 404, 409 |

Erreurs gérées par un `GlobalExceptionHandler` au format `ProblemDetail` : 400 (données invalides), 403 (autre patient que le sien), 404 (introuvable), 409 (conflit), 503 (MySQL indisponible). Sans jeton : 401 (voir Sécurité).

## Utilisé par les autres services

| Service | Appel (OpenFeign, résolu par Eureka) | Champs lus |
|---|---|---|
| Health Monitoring (Samar) | `GET /api/patients/{id}` à l'enregistrement d'un appareil | `id`, `nom`, `prenom` (404 = patient inconnu) |
| Emergency Incident (Khouloud) | `GET /api/patients/{id}/medical-record` à la création d'un incident | `patientId`, `groupeSanguin`, `allergies`, `antecedents` |
| Ambulance & Dispatch (Meriem) | `GET /api/patients/{id}` et `/medical-record` | `nom`, `prenom`, `telephone` ; `id`, `groupeSanguin`, `allergies`, `antecedents`, `traitements` |
| API Gateway | `/api/patients/**` → `lb://patient-service` | — |

## Données de démonstration

Au démarrage, si la base est vide, le service crée les patients attendus par les autres services
(`config/DataInitializer`, désactivable avec `SEED_DATA_ENABLED=false`) :

| Id | Patient | Dossier médical | Utilisé par |
|---|---|---|---|
| 1 | Mongi Sghari | O+, allergie à la pénicilline | comptes Keycloak `personne` et `famille` (`patient_id` = 1), missions de Dispatch |
| 2 | Fatma Belhaj | A+, ostéoporose | missions de Dispatch |
| 3 | Habib Trabelsi | B-, allergie à l'aspirine, diabète | arrivée de démonstration du service Hôpital |

Comptes correspondants : `mongi.sghari@najda.test`, `fatma.belhaj@najda.test` et `habib.trabelsi@najda.test`, mot de passe `najda2026`.
Contacts d'urgence : Nour Sghari (fille) pour le patient 1, Sami Belhaj (fils) pour le patient 2, Amel Trabelsi (épouse) pour le patient 3.

## Sécurité (Keycloak)

Le service est un **OAuth2 Resource Server**, comme la Gateway et Health Monitoring (`security/SecurityConfig`) :
il vérifie le jeton JWT Keycloak de chaque requête (signature, expiration, émetteur `http://localhost:8180/realms/najda`),
puis les rôles du claim `realm_access.roles`. La Gateway vérifie déjà le jeton ; le service le revérifie pour
contrôler les rôles et rester protégé si on l'appelle directement sur le port 8081.

| Requête | Rôles autorisés |
|---|---|
| `GET /api/patients/{id}`, `/medical-record`, `/emergency-contacts` | `ELDER`, `FAMILY`, `OPERATOR`, `PARAMEDIC`, `HOSPITAL`, `ADMIN` |
| `GET /api/patients`, `GET /api/patients/search` | `OPERATOR`, `PARAMEDIC`, `HOSPITAL`, `ADMIN` |
| `POST`, `PUT`, `DELETE` sur `/api/patients/**` | `ADMIN` |
| `/api/users/**` (comptes) | `ADMIN` |
| `/actuator/health`, `/actuator/info`, Swagger | sans jeton |

- **Confidentialité** : une famille (`FAMILY`) ou une personne âgée (`ELDER`) ne voit que **son** patient, celui de
  l'attribut Keycloak `patient_id` (`security/PatientAccess`, même règle que Health Monitoring). Autre patient : **403**.
- Sans jeton ou jeton invalide : **401**. Rôle insuffisant : **403**.
- Swagger UI : bouton **Authorize**, coller un jeton obtenu avec le client `najda-postman` (voir `Backend/keycloak/README.md`).
- `najda.security.enabled=false` ouvre tout (travail sans Keycloak). Pour le faire sur son poste sans toucher au code :
  créer `config/application.properties` (à côté du `pom.xml`, ignoré par Git) avec cette ligne.

**Appels des autres services** : l'appelant doit transmettre le jeton de l'utilisateur (intercepteur Feign
`bearerTokenRelay` de Health Monitoring). Un appel sans jeton, par exemple depuis un listener RabbitMQ où aucun
utilisateur n'est connecté, reçoit 401 : Incident et Dispatch passent alors sur leur repli (patient non résolu).

**docker-compose** : en décommentant le bloc `patient-service`, utiliser `<<: [*spring-common, *keycloak-jwt]`
pour que les clés publiques soient lues sur `keycloak:8180`.

## Tests

32 tests sans base de données ni Keycloak :

- 16 tests unitaires (JUnit 5 + Mockito) sur `PatientService`, `DossierMedicalService` et `ContactUrgenceService` : règle `Patient.id = User.id`, refus des doublons, suppression en cascade, appartenance d'un contact à son patient (repositories simulés) ;
- 2 tests des données de démonstration (`DataInitializer`) : patients 1 à 3 créés sur une base vide, rien ajouté sinon ;
- 14 tests de sécurité (`SecurityRulesTest`, faux jetons Keycloak avec `spring-security-test`) : 401 sans jeton, 403 pour une famille qui demande un autre patient, liste réservée au personnel, modifications réservées à l'administrateur, conversion des rôles Keycloak.

```
mvnw test -Dtest=*ServiceTest,SecurityRulesTest,DataInitializerTest
```

(`PatientServiceApplicationTests` démarre l'application complète et demande MySQL.)

## Observabilité (Spring Boot Actuator)

- Endpoints exposés : `/actuator/health`, `/actuator/info`, `/actuator/metrics`
- `eureka.client.healthcheck.enabled=true` : si MySQL tombe, l'instance passe **DOWN** dans Eureka.

## Lancement

1. MySQL sur le port 3306, utilisateur `root`, mot de passe `root` (ou variable d'environnement `DB_PASSWORD`). Avec Docker :
   ```
   docker run -d --name mysql-patient -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=najda_patient -p 3306:3306 mysql:8.4
   ```
   (arrêter d'abord un MySQL local s'il occupe déjà le port 3306).
2. Lancer `Backend/eureka-server` (port 8761).
3. Keycloak : `cd Backend` puis `docker compose up -d keycloak` (port 8180). Sans Keycloak, mettre `najda.security.enabled=false` (voir Sécurité).
4. Lancer `PatientServiceApplication` (port 8081). Les tables sont créées automatiquement.

## Image Docker

L'image est construite avec le `Dockerfile` multi-stage de ce dossier (Maven compile le jar, puis une image `eclipse-temurin:17-jre` l'exécute) et publiée sur Docker Hub.

- Docker Hub : https://hub.docker.com/r/nour511/najda-patient-service (tags `1.0` et `latest`)
- Récupérer l'image :
  ```
  docker pull nour511/najda-patient-service:1.0
  ```
- La construire en local, depuis la racine du dépôt :
  ```
  docker build -t najda/patient-service ./Backend/patient-service
  ```

## Captures

### Documentation Swagger (19 endpoints)
![Swagger UI](../../Documentation/Captures/patient-service/01-swagger-ui.png)

### /actuator/health
Base MySQL `UP`, service `UP` (capture prise sans le serveur Eureka démarré).
![Actuator health](../../Documentation/Captures/patient-service/02-actuator-health.png)

### Dossier médical lu par Incident et Dispatch
`GET /api/patients/1/medical-record` — **200 OK**
![Dossier médical du patient 1](../../Documentation/Captures/patient-service/03-api-dossier-medical.png)
