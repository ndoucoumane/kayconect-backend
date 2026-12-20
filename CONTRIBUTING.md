# Contribuer à KayConnect Backend

## Branches

- `main` : code en production.
- `develop` : branche de référence du développement.
- `feature/<n>-<description>` : une branche par lot ou fonctionnalité, créée depuis `develop`.

## Commits — Conventional Commits

```
<type>(<module>): <description à l'impératif>
```

Types : `feat`, `fix`, `refactor`, `test`, `docs`, `build`, `ci`, `chore`, `perf`, `security`.

Exemple : `feat(identity): add user registration endpoint`

## Conventions de code

- Java 21, conventions Java standard, indentation 4 espaces (voir `.editorconfig`).
- Jamais d'entité JPA exposée par un contrôleur : DTO de requête/réponse distincts.
- Logique métier dans les services, accès aux données dans les repositories.
- Toute évolution du schéma passe par une migration Flyway `V<n>__<description>.sql`.
- API versionnée sous `/api/v1`, erreurs au format RFC 9457 (Problem Details).
- Aucun secret dans le code ou les fichiers versionnés.

## Avant d'ouvrir une PR

```bash
./mvnw verify   # tests unitaires + intégration (Docker requis)
```
