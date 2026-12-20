package com.elyscard.subscriptions.application;

import com.elyscard.subscriptions.domain.Payment;
import com.elyscard.subscriptions.domain.PaymentStatus;
import com.elyscard.subscriptions.domain.Plan;

/**
 * @param status statut effectif (une commande non réglée à temps est expirée)
 */
public record PaymentView(Payment payment, Plan plan, PaymentStatus status) {
}
