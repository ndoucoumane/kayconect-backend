-- KayConnect : clés des modèles fournis alignées sur le nom de la marque (anciennement « kayconect-* »).
-- Les cartes référencent les versions de modèle par identifiant : seule la clé change.

UPDATE design_templates SET template_key = 'kayconnect-classic' WHERE template_key = 'kayconect-classic';
UPDATE design_templates SET template_key = 'kayconnect-nuit' WHERE template_key = 'kayconect-nuit';
