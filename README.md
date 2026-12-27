# Najda — Plateforme de détection d'urgence et d'envoi d'ambulance

> **Najda** (« secours » en arabe) surveille les personnes âgées grâce à une montre connectée, des capteurs ou un simulateur. Lorsqu'une chute ou une constante vitale anormale est détectée, la plateforme crée une alerte, affecte l'ambulance disponible la plus proche, oriente le patient vers un hôpital adapté et informe la famille en temps réel.

**ESPRIT — UP Web — Module Applications Web Distribuées (MT-41)**
**Classe 4SSA9 — Groupe 6 — Année universitaire 2026–2027**

---

## Équipe

| Membre | Microservice | Base de données | Port |
|---|---|---|---|
| Nour Sghari | Patient Service | MySQL | 8081 |
| Samar Zeidi | Health Monitoring Service | MongoDB | 8082 |
| Khouloud Sagar | Emergency (Incident) Service | PostgreSQL | 8083 |
| Farah Abidi | Hospital Service | MySQL | 8084 |
| Meriem Gadrib | Ambulance & Dispatch Service | PostgreSQL + PostGIS | 8085 |
| Mohamed Dhia Jaziri | Live Tracking Service | MongoDB | 8086 |
| Toute l'équipe | Notification Service | MongoDB | 8087 |

## Architecture

| Composant | Technologie | Port |
|---|---|---|
| Frontend | Angular | 4200 |
| API Gateway | Spring Cloud Gateway | 8080 |
| Eureka Server | Spring Cloud Netflix Eureka | 8761 |
| Config Server | Spring Cloud Config | 8888 |
| Keycloak | OAuth2 / OIDC, JWT, rôles | 8180 |
| RabbitMQ | Spring AMQP (communication asynchrone) | 5672 / 15672 |
| Microservices métier | Spring Boot 4.1 (Java 17) | 8081 à 8087 |

- **Une base de données par microservice**, aucune base partagée ; les références entre services se font par identifiant.
- **Synchrone (OpenFeign)** quand une réponse immédiate est nécessaire, **asynchrone (RabbitMQ)** pour diffuser les événements métier.
- Chaque service s'enregistre dans **Eureka**, expose sa santé avec **Spring Boot Actuator** et documente son API avec **Swagger / OpenAPI**.

## Structure du dépôt

```
najda-4ssa9-g6/
├── Backend/
│   ├── eureka-server/
│   ├── health-monitoring-service/
│   └── ... (un dossier par microservice)
├── Frontend/
├── Documentation/
│   └── Captures/
└── README.md
```

Branches : `main` (stable), `develop` (intégration), `feature/<service>` (une par membre).

## Lancement en local

**Prérequis :** Java 17+, Maven, Docker Desktop.

1. Démarrer les bases et le broker avec Docker :
   ```
   docker run -d --name mongo -p 27017:27017 mongo
   docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:management
   ```
2. Lancer **Backend/eureka-server** → http://localhost:8761
3. Lancer les microservices (ils s'enregistrent automatiquement dans Eureka).

## Avancement

| Composant | État |
|---|---|
| Eureka Server | ✅ |
| Health Monitoring Service | ✅ CRUD, détection, RabbitMQ, Actuator, Swagger, Dockerfile, sécurité Keycloak, tests unitaires de détection — [README](Backend/health-monitoring-service/README.md) |
| Emergency (Incident), Hospital, Ambulance & Dispatch, Live Tracking | ✅ poussés sur leurs branches `feature/<service>` |
| Patient Service | en cours |
| Notification Service | ✅ |
| API Gateway | ✅ routes Eureka (`lb://`), CORS, vérification du jeton JWT |
| Keycloak | ✅ realm `najda`, 6 rôles, comptes de test, comptes de service (montres, service Hôpital) — [README](Backend/keycloak/README.md) |
| docker-compose | ✅ toute la plateforme (`docker compose --profile apps up -d --build`) |
| Frontend Angular | ✅ un espace par rôle, connexion Keycloak |
| Config Server | à faire |
| Intégration de toutes les branches | en cours |
