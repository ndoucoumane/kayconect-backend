-- ElysCard : cartes physiques toujours disponibles, sans stock à approvisionner. Un support se
-- commande tant qu'il est proposé (« available ») ; les quantités et mouvements de stock disparaissent.

DROP TABLE stock_movements;
ALTER TABLE card_products DROP COLUMN stock_quantity;
