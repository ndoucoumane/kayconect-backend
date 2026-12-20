# ADR 0011 — Analytics : événements, anti-fraude, agrégation et confidentialité

- **Statut :** accepté
- **Date :** 2026-12-16
- **Remplace partiellement :** ADR 0006 (enregistrement et statistiques des scans)

## Contexte

Les utilisateurs et les entreprises veulent mesurer l'efficacité de leurs cartes (scans,
consultations, actions de contact) sans que KayConnect ne collecte de données personnelles sur les
visiteurs, et sans que les chiffres soient faussés par les robots ou les répétitions.

## Décisions

| Sujet | Décision |
|---|---|
| Modèle | Module `analytics`, table unique `card_events` : `SCAN` (source QR/NFC/LINK), `VIEW`, `PHONE_CLICK`, `WHATSAPP_CLICK`, `EMAIL_CLICK`, `WEBSITE_CLICK`, `VCARD_DOWNLOAD`, `SHARE`. Les scans du lot 5 (`card_scans`) y ont été repris par la migration V10. |
| Collecte | Serveur : scans (`/p`, `/c`), consultations (`GET /api/v1/public/cards/{id}`), vCard. Navigateur : clics et partages via `POST /api/v1/public/cards/{id}/events` (types limités). Seules les cartes publiquement visibles sont mesurées. |
| Anti-fraude | Robots (dont aperçus de liens) et répétitions d'un même visiteur pour un même événement en 30 min : conservés mais marqués et exclus. Événements navigateur limités à 60/heure/visiteur (429). |
| Confidentialité | Empreinte `HMAC(secret, jour + IP)` non corrélable d'un jour à l'autre ; type d'appareil ; pays lu dans un en-tête de confiance (`CF-IPCountry` par défaut, `KAYCONNECT_ANALYTICS_COUNTRY_HEADER`) ; ni IP, ni user-agent, ni ville conservés. |
| Agrégation | Tâche quotidienne (02:30 UTC, idempotente, verrou PostgreSQL) : `card_event_daily` et `card_event_country_daily` jusqu'à la veille. Les lectures combinent agrégats (jours agrégés) et événements bruts (jours suivants) : résultat identique avant et après. |
| Rétention | Événements bruts purgés après 13 mois (seulement s'ils sont agrégés) ; agrégats conservés. |
| Indicateurs | Par carte : totaux, taux de clic (actions de contact / consultations), visiteurs uniques journaliers, pays, série par jour ou par mois. Par organisation (`ANALYTICS_READ` : OWNER, ADMIN, MANAGER) : totaux, classement des cartes et des collaborateurs (titulaire actuel). Le titulaire voit les statistiques de ses cartes. |

## Conséquences

- Les « visiteurs uniques » sont des sommes de visiteurs distincts par jour (les empreintes changent
  chaque jour) : un visiteur revenu plusieurs jours compte plusieurs fois.
- La performance par collaborateur est attribuée au titulaire actuel de la carte (pas d'historique
  d'attribution).
- Derrière un proxy, l'IP réelle (empreinte, limitation) nécessite `forward-headers-strategy` (lot 16).
