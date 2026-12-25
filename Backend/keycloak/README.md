# Keycloak — connexion et rôles de Najda

Keycloak gère la connexion des utilisateurs et délivre les jetons **JWT** (OpenID Connect).
La **Gateway** vérifie chaque jeton avant de router la requête, et chaque service peut contrôler les rôles
(dossier technique, section 4.3).

```
Angular ──(1) connexion──► Keycloak :8180 ──(2) jeton JWT──► Angular
Angular ──(3) /api + Authorization: Bearer <JWT>──► Gateway :8080 ──(4) jeton valide ?──► microservice
```

## Démarrer Keycloak

Depuis le dossier `Backend` :

```powershell
docker compose up -d keycloak
```

- Le premier démarrage prend environ 1 minute (l'image fait environ 450 Mo).
- Le realm `najda` (fichier `realm-najda.json`) est importé automatiquement.
- Console d'administration : http://localhost:8180 (utilisateur `admin`, mot de passe `admin`).

> Le realm n'est importé que s'il n'existe pas encore. Après une modification de `realm-najda.json` :
> `docker compose rm -sf keycloak` puis `docker volume rm najda_keycloak-data`, puis on relance.

## Comptes de démonstration

Mot de passe de tous les comptes : **`najda2026`**

| Utilisateur | Rôle | Patient associé | Page d'accueil |
|---|---|---|---|
| `personne` | ELDER (personne âgée) | 1 | Bouton SOS |
| `famille` | FAMILY (famille / aidant) | 1 | Signes vitaux |
| `operateur` | OPERATOR | — | Incidents |
| `ambulancier` | PARAMEDIC | — | Ma mission |
| `hopital` | HOSPITAL | — | Arrivées |
| `admin` | ADMIN | — | Appareils (voit tous les espaces) |

Le patient d'une famille ou d'une personne âgée est l'attribut `patient_id` de l'utilisateur
(console Keycloak → Users → l'utilisateur → Attributes). Il est copié dans le jeton (claim `patient_id`).

## Contenu du realm `najda`

| Élément | Rôle |
|---|---|
| Rôles `ELDER`, `FAMILY`, `OPERATOR`, `PARAMEDIC`, `HOSPITAL`, `ADMIN` | Les 6 espaces de l'application |
| Rôle `DEVICE` | Montres et capteurs qui envoient des mesures |
| Client `najda-frontend` | Application Angular : client public, connexion avec PKCE, retour vers http://localhost:4200 |
| Client `najda-device` | Montres connectées : client confidentiel (*client credentials*), rôle DEVICE |
| Client `najda-hospital-service` | Service Hôpital : client confidentiel (*client credentials*), rôle HOSPITAL, pour lire les constantes vitales sans utilisateur connecté |
| Clients `najda-incident-service` et `najda-dispatch-service` | Services Incident (rôle OPERATOR) et Dispatch (rôle PARAMEDIC) : *client credentials*, pour lire le Patient Service à la réception d'un événement RabbitMQ |
| Client `najda-postman` | Tests Postman uniquement (connexion par mot de passe) — **à supprimer en production** |
| Jeton d'accès | Valide 15 minutes, renouvelé automatiquement par l'application |

## Obtenir un jeton pour Postman

**Utilisateur** (exemple : admin) — `POST http://localhost:8180/realms/najda/protocol/openid-connect/token`,
corps `x-www-form-urlencoded` :

| Clé | Valeur |
|---|---|
| grant_type | password |
| client_id | najda-postman |
| username | admin |
| password | najda2026 |

**Montre** (pour `POST /api/v1/measurements`) :

| Clé | Valeur |
|---|---|
| grant_type | client_credentials |
| client_id | najda-device |
| client_secret | najda-device-secret |

Copier `access_token` de la réponse, puis dans chaque requête : onglet **Authorization → Bearer Token**.
Le jeton se décode sur https://jwt.io (rôles dans `realm_access.roles`).

## Configuration côté services

Dans `application.properties` d'un service Spring (déjà fait pour la Gateway et Health Monitoring) :

```properties
najda.security.enabled=true
spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:8180/realms/najda
spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8180/realms/najda/protocol/openid-connect/certs
```

avec la dépendance `spring-boot-starter-security-oauth2-resource-server`.
Les rôles Keycloak deviennent `ROLE_ADMIN`, `ROLE_FAMILY`… (voir `SecurityConfig` de Health Monitoring
pour un exemple avec `hasRole(...)`).

## Travailler sans Keycloak

| Où | Réglage |
|---|---|
| Gateway et services | `najda.security.enabled=false` dans `application.properties` |
| Angular | `enabled: false` dans `src/app/core/auth/auth.config.ts` |

Les deux doivent être changés ensemble : avec la connexion désactivée côté Angular, aucun jeton n'est envoyé.

## Limites connues (mode développement)

- `start-dev` : HTTP sans TLS et base H2 interne. En production : HTTPS, base PostgreSQL, mots de passe forts.
- Le WebSocket du suivi en direct (`/ws/**`) n'est pas encore protégé : un navigateur ne peut pas y ajouter l'en-tête Authorization.
- Les services autres que Health Monitoring vérifient le jeton via la Gateway, mais pas encore les rôles eux-mêmes.
