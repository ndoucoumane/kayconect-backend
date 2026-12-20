# ADR 0014 — Cartes physiques : catalogue, stock, commandes et encaissement partagé

- **Statut :** accepté
- **Date :** 2026-12-16

## Contexte

KayConnect vend des cartes physiques (PVC, premium, métal ; QR Code seul ou puce NFC) qui partagent une
carte numérique. Il faut un catalogue administrable, un stock fiable, la livraison, le suivi et la
facturation, sans confondre la carte physique avec la carte numérique. L'encaissement, jusque-là interne
aux abonnements, doit servir aux deux ventes.

## Décisions

| Sujet | Décision |
|---|---|
| Encaissement | Nouveau module `payments` : port `PaymentProvider`, prestataire `MANUAL`, choix du prestataire (`PaymentProviders.resolve`), notifications signées idempotentes (`payment_events`, unique par prestataire et événement). Chaque module vendeur implémente `PayableOrders` : il reconnaît ses références (`KC-` abonnements, `CMD-` cartes), verrouille sa commande et applique le règlement. `payment_events` référence la commande par (`order_type`, `order_id`), sans clé étrangère vers un module. URL du webhook inchangée. Configuration déplacée sous `kayconnect.payments` (variables d'environnement inchangées). |
| Module | `physicalcards`, dépendant de `payments`, `invoicing`, `cards` (lecture `CardDirectory.find`), `authorization`, `identity`, `mailing`. Aucun module n'en dépend. |
| Catalogue | Table `card_products` : matière (`PVC`, `PREMIUM`, `METAL`) × technologie (`QR_ONLY`, `NFC`), prix TTC en XOF. Initial : PVC QR 5 000, PVC NFC 10 000, Premium QR 12 000, Premium NFC 18 000, Métal NFC 35 000. Code, matière et technologie fixes ; libellés, prix et disponibilité modifiables par SUPER_ADMIN, sans effet sur les commandes passées. Le public voit « en stock » mais pas la quantité. |
| Stock | `stock_quantity` = quantité disponible à la vente (jamais négative, contrainte en base). Toute variation est un `stock_movement` (entrée, ajustement, réservation, libération) avec le stock résultant, sous verrou pessimiste du support (ordre des identifiants : pas d'interblocage). Stock initial nul : à réapprovisionner. |
| Réservation | La commande réserve ses supports à sa création (refus `OUT_OF_STOCK` sans réservation partielle). Annulation ou expiration : les supports sont rendus. |
| Livraison | Zones à forfait (`delivery_zones` : Dakar 1 000, Sénégal hors Dakar 3 000), administrées par SUPER_ADMIN ; retrait gratuit au point configuré (`KAYCONNECT_PICKUP_ADDRESS`). Adresse et forfait figés à la commande. |
| Commande | Référence `CMD-XXXXXXXX`, réglée d'avance (prestataires de `payments`), valable 7 jours. Lignes (≤ 20, 1 à 100 exemplaires) : support et prix figés, carte numérique du client non archivée (personnelle, ou de l'organisation pour une commande d'organisation), nom et fonction imprimés facultatifs. Commande d'organisation : `BILLING_MANAGE` (propriétaires), comme l'abonnement. Commande inaccessible : 404. |
| Suivi | `PENDING_PAYMENT → PAID → IN_PRODUCTION → SHIPPED` (livraison, transporteur requis, numéro de suivi facultatif) ou `READY_FOR_PICKUP` (retrait) `→ DELIVERED` ; avant paiement `CANCELED` ou `EXPIRED`. Chaque changement est historisé (statut, note, date, auteur). Une commande échue est `EXPIRED` dès l'échéance ; une tâche horaire (verrou PostgreSQL) l'enregistre et rend le stock. |
| Paiement | Confirmation par SUPER_ADMIN (prestataire manuel) ou notification du prestataire (montant et devise exacts). Dans la même transaction : facture `CARD_ORDER` (une ligne par support, plus le forfait), puis une **carte physique** par exemplaire. |
| Carte physique | Entité distincte (`physical_cards`) : numéro de série opaque `PC-XXXXXXXXXX`, support, propriétaire, carte numérique liée et URL publique permanente qu'elle porte (`/p/{publicId}`, jamais de coordonnées). Le lien est figé (QR Code imprimé). `PENDING_DELIVERY` puis `DELIVERED` à la remise de la commande. |
| Emails | Commande (montant, échéance, consignes), paiement reçu, expédition (transporteur, suivi), mise à disposition (adresse de retrait) ; après validation de la transaction. |

## Conséquences

- Remboursement d'une commande réglée avant fabrication, avec avoir : [ADR 0017](0017-administration-audit.md).
- La puce NFC (identifiant, écriture NDEF, remplacement, désactivation) s'ajoute aux cartes physiques
  sans changer les commandes ([ADR 0015](0015-nfc.md)).
- Un prestataire en ligne branché pour les abonnements sert aussitôt aux commandes de cartes.
- Le stock disponible ne distingue pas les supports réservés des supports fabriqués : la fabrication
  s'appuie sur les commandes `PAID`/`IN_PRODUCTION`.
