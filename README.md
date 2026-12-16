# kayconect-backend

> **KayConect — Le contact devient connexion.**

Backend REST API de KayConect, une plateforme SaaS d'identité professionnelle numérique et de networking intelligent. Développé avec Java 21 et Spring Boot, il gère les profils professionnels, les cartes de visite numériques, les QR Codes, les accès NFC, les organisations, les contacts, les analytics et les abonnements.

## Stack

| Domaine | Technologie |
|---|---|
| Langage / framework | Java 21, Spring Boot 3.5, Maven (wrapper inclus) |
| Architecture | Monolithe modulaire vérifié par Spring Modulith ([ADR 0001](docs/adr/0001-modular-monolith.md)) |
| Données | PostgreSQL 16, Spring Data JPA / Hibernate, Flyway |
| Sécurité | Spring Security (stateless) |
| Documentation | springdoc-openapi, Swagger UI |
| Tests | JUnit 5, Mockito, Spring Boot Test, MockMvc, Testcontainers |

## Prérequis

- JDK 21
- Docker + Docker Compose (base locale et tests d'intégration)

## Démarrage rapide

```bash
cp .env.example .env            # adapter les valeurs si besoin
docker compose up -d            # PostgreSQL sur localhost:5440
./mvnw spring-boot:run          # profil dev par défaut
```

| URL | Description |
|---|---|
| http://localhost:8080/actuator/health | Santé de l'application et de la base |
| http://localhost:8080/swagger-ui.html | Swagger UI |
| http://localhost:8080/v3/api-docs | Spécification OpenAPI |

## Profils

| Profil | Usage | Particularités |
|---|---|---|
| `dev` | Développement local | Valeurs par défaut pour la base Docker, détails de santé visibles |
| `test` | Tests automatisés | Base fournie par Testcontainers |
| `prod` | Production | Aucun secret par défaut, logs JSON (ECS), Swagger désactivé par défaut |

Variables d'environnement (toutes préfixées `KAYCONECT_`) : voir [.env.example](.env.example).
En `dev`, les valeurs par défaut correspondent à celles de `docker-compose.yml` ; en `prod`, `KAYCONECT_DB_URL`, `KAYCONECT_DB_USERNAME` et `KAYCONECT_DB_PASSWORD` sont obligatoires.

## Tests

```bash
./mvnw test      # tests unitaires (*Tests)
./mvnw verify    # + tests d'intégration (*IT, Docker requis)
```

## Structure

```
src/main/java/com/kayconect/
├── KayconectApplication.java
├── common/               # noyau partagé : erreurs RFC 9457, audit, pagination, validations
├── core/                 # configuration technique : sécurité, OpenAPI, audit JPA
├── identity/             # utilisateurs (statut du compte, rôle plateforme)
├── authorization/        # contexte tenant, rôles d'organisation, permissions
├── memberships/          # appartenance utilisateur ↔ organisation
└── organizations/        # organisations (informations légales, identité visuelle, paramètres)
src/main/resources/
├── application*.yml      # configuration par profil
└── db/migration/         # migrations Flyway
docs/adr/                 # décisions d'architecture
```

Chaque nouveau module métier est un sous-package direct de `com.kayconect`.

Graphe de dépendances (vérifié par `ModularityTests`) :
`identity → common` · `authorization → identity, common` · `memberships → authorization, identity, common` ·
`organizations → memberships, authorization, common`.

## API (v1)

| Méthode | Endpoint | Permission |
|---|---|---|
| POST | `/api/v1/organizations` | compte actif (le créateur devient owner) |
| GET | `/api/v1/organizations` | compte actif (mes organisations) |
| GET | `/api/v1/organizations/{id}` | `ORGANIZATION_READ` |
| PUT | `/api/v1/organizations/{id}` | `ORGANIZATION_UPDATE` |
| GET | `/api/v1/organizations/{id}/members` | `MEMBER_READ` |
| POST | `/api/v1/organizations/{id}/members` | `MEMBER_MANAGE` (+ `MEMBER_MANAGE_OWNERS` pour un owner) |
| PATCH | `/api/v1/organizations/{id}/members/{membershipId}` | idem |
| DELETE | `/api/v1/organizations/{id}/members/{membershipId}` | idem |

Toutes les erreurs suivent RFC 9457 (Problem Details) avec une propriété `code` stable.
Multi-tenant et autorisations : voir [ADR 0002](docs/adr/0002-multi-tenancy-and-authorization.md).

> L'authentification (JWT) arrive au lot 2 : d'ici là, les endpoints `/api/v1/**` répondent 401.

## Contribuer

Voir [CONTRIBUTING.md](CONTRIBUTING.md).
