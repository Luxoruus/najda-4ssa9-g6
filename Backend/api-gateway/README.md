# API Gateway — Najda

Responsable : **Khouloud Sagar** · Port : **8080** · Spring Cloud Gateway (WebFlux) + Eureka

La Gateway est le **point d'entrée unique** du projet. Le frontend Angular n'appelle que `http://localhost:8080`, et la Gateway transmet chaque requête au bon microservice. Elle trouve ce microservice par son nom dans **Eureka** (`lb://nom-du-service`) et répartit la charge s'il y a plusieurs instances.

## Routes

| Chemin appelé sur la Gateway | Microservice (nom Eureka) |
|---|---|
| `/api/patients/**`, `/api/users/**` | `patient-service` |
| `/api/v1/devices/**`, `/api/v1/measurements/**`, `/api/v1/thresholds/**`, `/api/v1/anomalies/**`, `/api/v1/sos` | `health-monitoring-service` |
| `/api/v1/incidents/**`, `/api/v1/alerts/**` | `emergency-incident-service` |
| `/api/hospitals/**` | `hospital-service` |
| `/api/v1/ambulances/**`, `/api/v1/crews/**`, `/api/v1/dispatches/**`, `/api/v1/events/**` | `ambulance-dispatch-service` |
| `/api/v1/tracking/**` | `live-tracking-service` |
| `/ws/v1/tracking/live/**` (WebSocket) | `live-tracking-service` |
| `/api/v1/notifications/**` | `notification-service` |

Les routes sont déclarées en Java dans `GatewayRoutesConfig`.

## CORS

CORS est configuré **une seule fois** dans la Gateway (`CorsConfig`) pour autoriser Angular (`http://localhost:4200`).
Si un service ajoute aussi ses propres en-têtes CORS, le filtre `DedupeResponseHeader` n'en garde qu'un, car le navigateur refuse un en-tête en double.

## Lancer

1. `eureka-server` (port 8761)
2. les microservices
3. la Gateway : `mvn spring-boot:run`

Exemples :
- http://localhost:8080/api/v1/incidents → emergency-incident-service
- http://localhost:8080/api/hospitals → hospital-service
- http://localhost:8080/actuator/health → état de la Gateway
- http://localhost:8761 → `API-GATEWAY` apparaît dans Eureka

Si un service n'est pas lancé, la Gateway répond **503 Service Unavailable** pour ses routes.

## Sécurité (Keycloak)

La Gateway est un **OAuth2 Resource Server** (`config/SecurityConfig.java`) :

- toute requête `/api/**` doit porter `Authorization: Bearer <JWT>` délivré par Keycloak (realm `najda`) ;
- la Gateway vérifie la signature (clés publiques de Keycloak) et l'expiration, sinon elle répond **401** ;
- l'en-tête `Authorization` est transmis au microservice, qui peut contrôler les rôles ;
- les requêtes CORS `OPTIONS`, `/actuator/health` et le WebSocket `/ws/**` restent ouverts.

Le filtre CORS passe avant la sécurité (`@Order(HIGHEST_PRECEDENCE)` dans `CorsConfig`).

Pour travailler sans Keycloak : `najda.security.enabled=false` dans `application.properties`.
Démarrage de Keycloak, comptes de démonstration et jetons pour Postman : voir `Backend/keycloak/README.md`.
