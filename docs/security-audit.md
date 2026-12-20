# Audit de sécurité — ElysCard Backend

- **Date :** 2026-12-17 (lot 16)
- **Périmètre :** API REST (17 modules), configuration de production, pile Docker, chaîne d'intégration.
- **Méthode :** revue de la configuration et du code, contrôles automatisés ajoutés à la suite de tests,
  vérification de la pile de production réelle (Docker Compose, Caddy, HTTPS).

## Contrôles automatisés (exécutés à chaque build)

| Contrôle | Test | Résultat |
|---|---|---|
| Chaque endpoint non public refuse l'accès anonyme (401) ; liste des endpoints publics explicite | `EndpointSecurityIT` | Conforme (plus de 150 endpoints protégés) |
| Isolation entre organisations et utilisateurs (lecture, modification, listes) | `TenantIsolationIT`, tests d'isolation de chaque module | Conforme |
| Permissions par rôle d'organisation, administration réservée à SUPER_ADMIN | tests d'intégration des modules | Conforme |
| En-têtes de sécurité, CORS limité au frontend | `HttpHardeningIT` | Conforme |
| Limitation de débit (authentification, anonyme, authentifié) | `RateLimitIT` | Conforme |
| Journal d'audit inaltérable et vérifiable | `AuditLogIT` | Conforme |
| Frontières entre modules | `ModularityTests` | Conforme |
| Clés étrangères indexées, clés primaires présentes | `DatabaseIndexesIT` | Conforme (31 index ajoutés, V17) |

## Revue

| Domaine | Constat | Statut |
|---|---|---|
| Authentification | JWT HMAC (secret ≥ 32 caractères, refusé sinon), access token 15 min, refresh token rotatif révocable, sessions révoquées à la suspension, au changement et à la réinitialisation du mot de passe | Conforme |
| Mots de passe | BCrypt coût 12, politique de longueur, verrouillage après échecs répétés, réponses identiques pour un compte inconnu | Conforme |
| Secrets | Aucun secret par défaut en production, variables d'environnement, `.env.prod` hors dépôt | Conforme |
| Données personnelles | DTO publics filtrés, IP des visiteurs pseudonymisée (HMAC quotidien), effacement des contacts, liens à usage unique effacés des notifications | Conforme |
| Fichiers | Type réel détecté, tailles bornées, URLs présignées à durée limitée | Conforme |
| Paiements | Notifications signées, idempotentes, montant et devise vérifiés | Conforme |
| NFC | UID jamais utilisé pour authentifier, session d'association à usage unique | Conforme |
| Transport | HTTPS automatique (Caddy), HSTS 1 an, redirection HTTP → HTTPS, HTTP/2 et HTTP/3 | Conforme |
| En-têtes | CSP `default-src 'none'`, `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy: no-referrer`, `Permissions-Policy` ; en-tête `Server` retiré | Conforme |
| IP du client | Tomcat accepte `X-Forwarded-For` des seuls proxys internes ; Caddy ignore ceux des clients | Conforme |
| Pays des statistiques | `CF-IPCountry` falsifiable sans Cloudflare : **corrigé**, retiré par Caddy | Corrigé |
| Surface exposée | Seul Caddy publié ; base et supervision (8081) internes, bucket de fichiers privé (URLs pré-signées) ; Swagger désactivé ; erreurs sans trace ni message interne | Conforme |
| Conteneur | Image JRE, utilisateur non root, limite mémoire, arrêt gracieux | Conforme |
| Dépendances | Dependabot hebdomadaire (Maven, images, actions) | Mis en place |

## Risques résiduels et recommandations

1. **Limitation de débit par instance** (en mémoire) : à partager via Redis avant d'exécuter plusieurs
   instances ; compléter par un pare-feu applicatif ou un CDN en cas d'attaque volumétrique.
2. **Administration** : compte SUPER_ADMIN sans second facteur — ajouter une authentification à deux
   facteurs pour les administrateurs avant d'élargir l'équipe.
3. **Analyse de vulnérabilités** : ajouter une analyse d'image (ex. Trivy) au pipeline et un test
   d'intrusion externe avant l'ouverture commerciale.
4. **Journal d'audit** : exporter régulièrement la dernière empreinte hors du serveur.
5. **Accès SSH** : clés uniquement, pas de connexion root, pare-feu limité à 22/80/443.
