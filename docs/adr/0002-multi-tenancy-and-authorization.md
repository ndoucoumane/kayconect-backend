# ADR 0002 — Multi-tenant et autorisations

- **Statut :** accepté
- **Date :** 2026-12-16

## Contexte

KayConnect sert des particuliers et des entreprises. Un utilisateur peut appartenir à plusieurs
organisations avec des rôles différents ; l'équipe KayConnect administre la plateforme.

## Décisions

### Trois niveaux de contexte

| Contexte | Usage | Résolution |
|---|---|---|
| `PERSONAL` | Espace individuel | utilisateur authentifié dont le compte est `ACTIVE` |
| `ORGANIZATION` | Espace entreprise | + membership `ACTIVE` dans l'organisation ciblée |
| `PLATFORM` | Administration globale | + rôle plateforme `SUPER_ADMIN` |

Le contexte est construit uniquement par `AuthorizationService` et transmis aux services sous forme de
`TenantContext` vérifié.

### Isolation des données (base partagée, colonne discriminante)

- Une seule base et un seul schéma ; chaque donnée organisationnelle porte `organization_id`.
- L'organisation est **explicite dans l'URL** (`/organizations/{organizationId}/…`) et vérifiée à
  chaque requête ; aucune organisation « courante » implicite (en-tête, session).
- Toute recherche par identifiant est **bornée à l'organisation du contexte**
  (ex. `findByIdAndOrganizationIdAndStatus`) : substituer l'identifiant d'une ressource d'une autre
  organisation renvoie 404.
- Une organisation dont l'utilisateur n'est pas membre est traitée comme **inexistante (404)**,
  sans distinguer « interdite » et « absente ».
- `SUPER_ADMIN` n'a **aucun accès implicite** aux données d'une organisation : l'administration
  passera par des endpoints `/platform` dédiés et audités (lot 15).

### Rôles et permissions

- Rôles d'organisation : `ORGANIZATION_OWNER`, `ORGANIZATION_ADMIN`, `MANAGER`, `MEMBER`, `VIEWER`.
- Rôle plateforme : `SUPER_ADMIN` (porté par l'utilisateur, pas par un membership).
- Les services vérifient des **permissions** (`ORGANIZATION_UPDATE`, `MEMBER_MANAGE`…), jamais des
  rôles. La matrice rôle → permissions est centralisée dans `RolePermissions`.
- Attribuer, modifier ou retirer un owner exige `MEMBER_MANAGE_OWNERS` (owner uniquement) :
  pas d'escalade de privilège.
- Une organisation conserve toujours au moins un owner actif ; les opérations concurrentes sont
  sérialisées par un verrou pessimiste sur les owners.

### Découplage des modules

`authorization` expose le port `OrganizationRoleProvider`, implémenté par `memberships`.
Ainsi `memberships → authorization` sans cycle inverse.

## Conséquences

- Simplicité opérationnelle (une base) ; l'isolation repose sur le code et est couverte par des
  tests d'isolation dédiés (`TenantIsolationIT`) qui devront être étendus à chaque nouveau module.
- Une évolution vers PostgreSQL Row Level Security reste possible sans changer l'API.
