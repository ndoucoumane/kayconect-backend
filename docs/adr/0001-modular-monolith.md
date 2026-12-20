# ADR 0001 — Monolithe modulaire

- **Statut :** accepté
- **Date :** 2026-12-16

## Contexte

KayConnect est un SaaS multi-tenant appelé à couvrir de nombreux domaines (identité, organisations,
cartes, QR/NFC, contacts, analytics, abonnements, commandes). L'équipe et le trafic initiaux ne
justifient pas la complexité opérationnelle des microservices.

## Décision

- Un seul déployable Spring Boot (Java 21, Spring Boot 3.5.x), organisé en **modules métier**.
- Chaque sous-package direct de `com.kayconnect` est un module (`core`, puis `identity`,
  `organizations`, `cards`, …). Les classes publiques à la racine d'un module constituent son API ;
  les sous-packages sont internes.
- Les frontières sont vérifiées automatiquement par **Spring Modulith** (`ModularityTests`) :
  pas de cycle, pas d'accès aux internes d'un autre module.
- Organisation d'un module :
  - racine du package : **API publique** du module (services et types partagés avec les autres modules) ;
  - `web` (contrôleurs + DTO), `application` (services internes), `domain` (entités, règles),
    `infrastructure` (repositories, adaptateurs) : **internes** au module.
- `common` est un module ouvert (noyau partagé : exceptions, audit, pagination, validations) et ne
  dépend d'aucun module métier.
- Les modules se référencent par identifiant (UUID), jamais par association JPA.
- Schéma de base unique PostgreSQL, évolutions exclusivement via Flyway ; Hibernate en `validate`.

## Conséquences

- Déploiement et transactions simples ; refactorings inter-modules peu coûteux.
- Un module pourra être extrait en service si un besoin réel apparaît, grâce aux frontières déjà testées.
- La discipline de dépendances est garantie par les tests, pas seulement par convention.
