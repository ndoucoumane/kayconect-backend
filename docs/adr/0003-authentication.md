# ADR 0003 — Authentification et sessions

- **Statut :** accepté
- **Date :** 2026-12-16

## Contexte

L'API REST est consommée par un frontend indépendant (web, puis mobile). Il faut une
authentification sans session HTTP serveur, révocable immédiatement et résistante au vol de tokens.

## Décisions

| Sujet | Décision |
|---|---|
| Access token | JWT HS256 (Spring Security Resource Server / Nimbus), 15 min. Claims : `sub` (userId), `sid` (session), `jti`, `iss`. Aucune donnée personnelle. |
| Secret | `KAYCONNECT_JWT_SECRET`, ≥ 32 caractères, validé au démarrage. Aucune valeur par défaut en `prod`. |
| Révocation immédiate | À chaque requête, la session `sid` doit être active (lecture par clé primaire). Déconnexion, révocation d'appareil, changement de mot de passe et suspension prennent effet sans attendre l'expiration du JWT. |
| Refresh token | Opaque `<sessionId>.<secret 256 bits>`, transmis dans le corps JSON, 30 jours glissants. Seule l'empreinte SHA-256 est stockée. |
| Rotation | Chaque refresh remplace le secret. Présenter l'ancien secret = vol présumé → la session est révoquée. Les rotations concurrentes sont sérialisées (verrou pessimiste). Le frontend doit donc sérialiser ses appels à `/auth/refresh`. |
| Mots de passe | BCrypt coût 12 via `DelegatingPasswordEncoder` (préfixe `{bcrypt}`, migration Argon2 possible par re-hachage à la connexion). Politique NIST SP 800-63B : 10 à 128 caractères, pas de règle de composition, refus des mots de passe triviaux. |
| Brute force | 5 échecs consécutifs → verrouillage de 15 minutes (429), compteur remis à zéro au succès. Verrou temporaire : pas de blocage définitif exploitable. |
| Anti-énumération | Inscription (202), mot de passe oublié (202) et renvoi de vérification (202) répondent à l'identique ; échec de connexion identique pour un email inconnu (hachage factice pour un temps comparable). |
| Comptes non vérifiés | Connexion autorisée, accès restreint : profil et sessions uniquement ; les actions métier exigent un compte `ACTIVE`. |
| Comptes suspendus/désactivés | Connexion refusée (403). Le module Identity publie `UserStatusChanged` ; Authentication révoque toutes les sessions dans la même transaction. |
| Tokens à usage unique | Vérification d'email 24 h, réinitialisation 1 h. Empreinte SHA-256, un seul token valide par usage, anti-spam de 60 s. |
| Emails | Port `AccountEmailSender` ; implémentation SMTP minimale, envoyée après commit (un échec d'envoi n'annule pas l'opération). Le lot 14 la remplacera par le module Notifications. |

## Conséquences

- Une requête authentifiée coûte une lecture de session en base ; acceptable et optimisable
  (cache Redis) si la charge le justifie (lot 16).
- Le rate limiting par IP n'est pas couvert ici (lot 16).
