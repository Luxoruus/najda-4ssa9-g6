# Lancement avec Docker

Le fichier `Backend/docker-compose.yml` lance toute la plateforme Najda. Il a deux modes.

## 1. Infrastructure seule (developpement)

```
cd Backend
docker compose up -d
```

Lance RabbitMQ et une base par microservice, sur les ports deja utilises dans les
`application.properties`. On lance ensuite Eureka et son service depuis IntelliJ, sans rien modifier.

| Conteneur | Image | Port machine | Utilise par |
|---|---|---|---|
| rabbitmq | rabbitmq:3-management | 5672 / 15672 | tous |
| mongo-health | mongo:7 | 27017 | health-monitoring-service |
| postgres-incident | postgres:16 | 5432 | emergency-incident-service |
| mysql-hospital | mysql:8.4 | 3307 | hospital-service |
| postgres-dispatch | postgis/postgis:16-3.4 | 5433 | ambulance-dispatch-service |
| mongo-tracking | mongo:7 | 27018 | live-tracking-service |
| mongo-notification | mongo:7 | 27019 | notification-service |

## 2. Plateforme complete

```
cd Backend
docker compose --profile apps up -d --build
```

Ajoute Eureka (8761), l'API Gateway (8080) et les microservices (8082 a 8087).
Chaque service est compile dans Docker avec `docker/Dockerfile.service` (Maven dans le conteneur),
il n'y a donc pas besoin de lancer `mvn package` avant. Le premier build est long (telechargement
des dependances), les suivants utilisent le cache.

Ce mode demande que tous les dossiers de services soient presents, donc apres la fusion
des branches `feature/*`.

Verifications :
- Eureka : http://localhost:8761 (tous les services doivent apparaitre)
- Gateway : http://localhost:8080/actuator/health
- RabbitMQ : http://localhost:15672 (guest / guest)

## Commandes utiles

```
docker compose ps                                  # etat des conteneurs
docker compose logs -f emergency-incident-service  # logs d'un service
docker compose --profile apps down                 # tout arreter
docker compose --profile apps down -v              # tout arreter et effacer les donnees
```

Le Patient Service sera ajoute (blocs deja prevus en commentaire) quand sa branche sera poussee.
