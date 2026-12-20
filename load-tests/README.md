# Tests de charge

Script [k6](https://k6.io) `kayconnect.js` : trafic d'une carte partagée.

| Scénario | Débit | Requêtes | Seuil p95 |
|---|---|---|---|
| Visiteurs : page publique de la carte puis scan QR (`/p/...` → 302) | montée à 100 visites/s, 1 min à 100/s | 2 par visite | < 300 ms |
| Membres : `GET /users/me`, `GET /cards` | 20/s | 2 | < 300 ms |
| Connexions (BCrypt) | 2/s | 1 | < 800 ms |

Seuils globaux : moins de 1 % d'erreurs, plus de 99 % de vérifications réussies.

## Exécution

Contre la pile de production locale (`docker-compose.prod.yml`), avec une boîte Mailpit attachée au réseau
pour la vérification du compte de test et la limitation de débit désactivée (`KAYCONNECT_RATE_LIMIT_ENABLED=false`,
tout le trafic venant d'une seule IP) :

```bash
docker run -d --name kc-mailpit --network kayconnect-prod_default axllent/mailpit:v1.27
docker run --rm --network kayconnect-prod_default -v "$PWD/load-tests:/scripts:ro" grafana/k6:0.57.0 run \
  -e BASE_URL=http://app:8080 -e MAILPIT_URL=http://kc-mailpit:8025 /scripts/kayconnect.js
```

## Résultats (2026-12-17, poste de développement WSL2, une instance, image de production)

| Mesure | Résultat |
|---|---|
| Requêtes | 20 809 en 1 min 42 s (≈ 204/s), 0 erreur |
| Vérifications | 100 % (20 801/20 801) |
| p95 visiteurs | 10,9 ms |
| p95 API authentifiée | 8,2 ms |
| p95 connexion | 396 ms (coût BCrypt volontaire) |
| p95 global | 11,5 ms |
