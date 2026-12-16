# ADR 0001 — Monolithe modulaire

- **Statut :** accepté
- **Date :** 2026-12-16

## Contexte

KayConect est un SaaS multi-tenant appelé à couvrir de nombreux domaines (identité, organisations,
cartes, QR/NFC, contacts, analytics, abonnements, commandes). L'équipe et le trafic initiaux ne
justifient pas la complexité opérationnelle des microservices.

## Décision

- Un seul déployable Spring Boot (Java 21, Spring Boot 3.5.x), organisé en **modules métier**.
- Chaque sous-package direct de `com.kayconect` est un module (`core`, puis `identity`,
  `organizations`, `cards`, …). Les classes publiques à la racine d'un module constituent son API ;
  les sous-packages sont internes.
- Les frontières sont vérifiées automatiquement par **Spring Modulith** (`ModularityTests`) :
  pas de cycle, pas d'accès aux internes d'un autre module.
- Organisation interne d'un module : `api` (contrôleurs + DTO), `application` (services),
  `domain` (entités, règles), `infrastructure` (repositories, adaptateurs).
- Schéma de base unique PostgreSQL, évolutions exclusivement via Flyway ; Hibernate en `validate`.

## Conséquences

- Déploiement et transactions simples ; refactorings inter-modules peu coûteux.
- Un module pourra être extrait en service si un besoin réel apparaît, grâce aux frontières déjà testées.
- La discipline de dépendances est garantie par les tests, pas seulement par convention.
