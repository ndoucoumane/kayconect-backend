-- KayConect — lot 16 : indexation des clés étrangères.
-- Chaque clé étrangère est couverte par un index (jointures, filtres par auteur ou par offre, contrôles
-- d'intégrité) : vérifié par DatabaseIndexesIT. Index partiels sur les colonnes le plus souvent nulles.

CREATE INDEX ix_card_order_items_digital_card_id ON card_order_items (digital_card_id);
CREATE INDEX ix_card_order_status_changes_changed_by ON card_order_status_changes (changed_by) WHERE changed_by IS NOT NULL;
CREATE INDEX ix_card_orders_confirmed_by ON card_orders (confirmed_by) WHERE confirmed_by IS NOT NULL;
CREATE INDEX ix_card_orders_credit_note_id ON card_orders (credit_note_id) WHERE credit_note_id IS NOT NULL;
CREATE INDEX ix_card_orders_delivery_zone_id ON card_orders (delivery_zone_id) WHERE delivery_zone_id IS NOT NULL;
CREATE INDEX ix_card_orders_invoice_id ON card_orders (invoice_id) WHERE invoice_id IS NOT NULL;
CREATE INDEX ix_card_orders_requested_by ON card_orders (requested_by);
CREATE INDEX ix_contact_erasures_erased_by ON contact_erasures (erased_by);
CREATE INDEX ix_contact_interactions_author_user_id ON contact_interactions (author_user_id);
CREATE INDEX ix_contact_notes_author_user_id ON contact_notes (author_user_id);
CREATE INDEX ix_contacts_source_card_id ON contacts (source_card_id) WHERE source_card_id IS NOT NULL;
CREATE INDEX ix_nfc_association_sessions_chip_id ON nfc_association_sessions (chip_id) WHERE chip_id IS NOT NULL;
CREATE INDEX ix_nfc_association_sessions_digital_card_id ON nfc_association_sessions (digital_card_id);
CREATE INDEX ix_nfc_association_sessions_physical_card_id ON nfc_association_sessions (physical_card_id) WHERE physical_card_id IS NOT NULL;
CREATE INDEX ix_nfc_chip_events_actor_id ON nfc_chip_events (actor_id);
CREATE INDEX ix_nfc_chip_events_digital_card_id ON nfc_chip_events (digital_card_id);
CREATE INDEX ix_nfc_chip_events_physical_card_id ON nfc_chip_events (physical_card_id) WHERE physical_card_id IS NOT NULL;
CREATE INDEX ix_nfc_chip_events_related_chip_id ON nfc_chip_events (related_chip_id) WHERE related_chip_id IS NOT NULL;
CREATE INDEX ix_nfc_chips_replaced_by ON nfc_chips (replaced_by) WHERE replaced_by IS NOT NULL;
CREATE INDEX ix_organization_designs_template_version_id ON organization_designs (template_version_id);
CREATE INDEX ix_organization_invitations_accepted_user_id ON organization_invitations (accepted_user_id) WHERE accepted_user_id IS NOT NULL;
CREATE INDEX ix_organization_invitations_invited_by ON organization_invitations (invited_by);
CREATE INDEX ix_physical_cards_product_id ON physical_cards (product_id);
CREATE INDEX ix_professional_profiles_photo_media_id ON professional_profiles (photo_media_id) WHERE photo_media_id IS NOT NULL;
CREATE INDEX ix_subscription_payments_confirmed_by ON subscription_payments (confirmed_by) WHERE confirmed_by IS NOT NULL;
CREATE INDEX ix_subscription_payments_credit_note_id ON subscription_payments (credit_note_id) WHERE credit_note_id IS NOT NULL;
CREATE INDEX ix_subscription_payments_invoice_id ON subscription_payments (invoice_id) WHERE invoice_id IS NOT NULL;
CREATE INDEX ix_subscription_payments_plan_id ON subscription_payments (plan_id);
CREATE INDEX ix_subscription_payments_requested_by ON subscription_payments (requested_by);
CREATE INDEX ix_subscriptions_billing_user_id ON subscriptions (billing_user_id);
CREATE INDEX ix_subscriptions_plan_id ON subscriptions (plan_id);
