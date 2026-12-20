# ADR 0013 — Facturation

- **Statut :** accepté
- **Date :** 2026-12-16

## Contexte

Les abonnements (lot 11), puis les commandes de cartes physiques (lot 12), doivent produire des
factures opposables : numérotation continue, contenu non modifiable après émission, mentions du vendeur
et du client, document téléchargeable.

## Décisions

| Sujet | Décision |
|---|---|
| Module | `invoicing`, indépendant des ventes : API `InvoiceService.issue(InvoiceDraft)`, appelée dans la transaction de l'opération facturée (propagation `MANDATORY`). Il dépend d'Identity et d'Organizations pour les mentions du client. |
| Idempotence | Une facture par opération : unique (`source_type`, `source_id`) ; une émission répétée renvoie la facture existante. |
| Numérotation | `{préfixe}-{année}-{séquence sur 6 chiffres}` (ex. `KC-2026-000123`), séquence par année UTC dans `invoice_sequences`, incrémentée par `INSERT … ON CONFLICT DO UPDATE … RETURNING` dans la transaction d'émission : une émission annulée annule son numéro, la séquence reste sans trou. |
| Immuabilité | Pas de méthode de modification ; triggers PostgreSQL refusant tout `UPDATE`/`DELETE` sur `invoices` et `invoice_lines`. |
| Mentions | Vendeur (configuration `KAYCONNECT_INVOICE_SELLER_*`) et client (nom et email de l'utilisateur, ou raison sociale, adresse, NINEA et RCCM de l'organisation) copiés à l'émission. |
| Montants | Prix TTC, en unités de la devise ; taxe incluse au taux configuré (`KAYCONNECT_INVOICE_TAX_RATE_BP`, points de base, 0 par défaut) : HT = TTC / (1 + taux) arrondi, taxe = TTC − HT. Une ligne négative porte une déduction (crédit). |
| PDF | Apache PDFBox, A4, police Helvetica standard (caractères non encodables remplacés). Produit et stocké (`invoices/{id}.pdf`) après validation de l'émission ; régénéré à l'identique s'il manque. |
| Accès | Facture personnelle : son client. Facture d'organisation : `BILLING_MANAGE`. Liste globale : SUPER_ADMIN. Une facture inaccessible est introuvable (404). |

## Conséquences

- Une correction passe par un avoir (`AV-AAAA-NNNNNN`, séquence propre), jamais par une modification ([ADR 0017](0017-administration-audit.md)).
- Le stockage du PDF n'est pas transactionnel : un échec est journalisé et le document est régénéré au
  téléchargement.
