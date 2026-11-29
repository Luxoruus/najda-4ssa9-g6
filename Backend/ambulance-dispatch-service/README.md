# Najda — Ambulance & Dispatch Service

**Responsable :** Meriem Gadrib (`4SSA9 — Groupe 6`, ESPRIT)  
**Port :** `8085` · **Base :** PostgreSQL + PostGIS (`localhost:5433/najda_dispatch`)  
**Stack :** Spring Boot `4.1.2`, Spring Cloud `2025.1.4`, Java `17`, Hibernate Spatial (PostGIS), OpenFeign, RabbitMQ, Eureka, Actuator, Swagger/OpenAPI

---

## 1. Démarrage rapide

### Option A — Avec PostgreSQL + PostGIS Docker (Configuration équipe)
1. Lancer la base PostGIS dédiée sur le port **5433** :
   ```bash
   docker run -d --name postgis-dispatch -e POSTGRES_DB=najda_dispatch -e POSTGRES_PASSWORD=postgres -p 5433:5432 postgis/postgis
   ```
2. Lancer RabbitMQ (optionnel — si absent, les événements restent dans l'outbox en `PENDING_PUBLISH` et sont republiés toutes les 30s) :
   ```bash
   docker run -d --name najda-rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management-alpine
   ```
3. Démarrer le microservice :
   ```bash
   mvn spring-boot:run
   ```

### Option B — Mode autonome rapide sans Docker (`dev`)
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

- **Swagger UI :** http://localhost:8085/swagger-ui.html
- **Actuator Health :** http://localhost:8085/actuator/health
- **Actuator Info :** http://localhost:8085/actuator/info

---

## 2. Endpoints REST (`/api/v1/...`)

| Ressource | Méthode | URI | Rôle |
|---|---|---|---|
| Ambulances | `GET` | `/api/v1/ambulances?status=&type=` | Lister et filtrer la flotte |
| Ambulances | `POST` | `/api/v1/ambulances` | Ajouter une ambulance (`Point` PostGIS 4326) |
| Ambulances | `GET · PUT · DELETE` | `/api/v1/ambulances/{id}` | Consulter, modifier, supprimer |
| Ambulances | `PATCH` | `/api/v1/ambulances/{id}/status` | Changer statut (`AVAILABLE`, `BUSY`, `OFFLINE`) |
| Ambulances | `PATCH` | `/api/v1/ambulances/{id}/location` | Mettre à jour le GPS en direct |
| Ambulances | `GET` | `/api/v1/ambulances/nearest?lat=&lng=` | Ambulances disponibles proches |
| Équipages | `GET · POST` | `/api/v1/crews` | Lister et créer un équipage |
| Équipages | `PATCH` | `/api/v1/crews/{id}/activation?active=` | Activer / terminer une garde |
| Missions | `POST` | `/api/v1/dispatches` | Affectation manuelle (opérateur) |
| Missions | `POST` | `/api/v1/dispatches/auto` | Affectation auto PostGIS (5/10/25/50 km) + Hospital Feign |
| Missions | `GET` | `/api/v1/dispatches/current` | Mission courante de l'ambulancier |
| Missions | `GET` | `/api/v1/dispatches/patient/{patientId}` | Toutes les missions d'un patient (`patientId` au centre) |
| Missions | `PATCH` | `/api/v1/dispatches/{id}/status` | `ASSIGNED → EN_ROUTE → ON_SITE → TRANSPORTING → AT_HOSPITAL → COMPLETED` |
| Missions | `POST` | `/api/v1/dispatches/{id}/cancel` | Annuler la mission et libérer l'ambulance |
| Événements | `GET` | `/api/v1/events/outbox` | Consulter l'outbox des événements |

---

## 3. Build Docker
```bash
mvn clean package -DskipTests
docker build -t najda/ambulance-dispatch .
```

---

## 4. Captures d'écran (Atelier Eureka / Actuator / CRUD Postman)

> Remplacer les emplacements ci-dessous par vos captures avant le rendu final CC :

- [ ] **Dashboard Eureka** (`http://localhost:8761`) montrant `AMBULANCE-DISPATCH-SERVICE` en statut `UP`
- [ ] **`/actuator/health`** (`http://localhost:8085/actuator/health`) montrant `db`, `diskSpace`, `pendingEvents`
- [ ] **`/actuator/info`** (`http://localhost:8085/actuator/info`) montrant les métadonnées `Meriem Gadrib`
- [ ] **Tests Postman / Swagger** du CRUD ambulances, équipages et affectation d'une mission
