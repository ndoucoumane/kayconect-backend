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
└── core/                 # module transverse (configuration sécurité, OpenAPI)
src/main/resources/
├── application*.yml      # configuration par profil
└── db/migration/         # migrations Flyway
docs/adr/                 # décisions d'architecture
```

Chaque nouveau module métier est un sous-package direct de `com.kayconect`.

## Contribuer

Voir [CONTRIBUTING.md](CONTRIBUTING.md).
