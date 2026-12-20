package com.kayconnect.subscriptions.application;

import com.kayconnect.subscriptions.domain.Payment;
import com.kayconnect.subscriptions.domain.PaymentStatus;
import com.kayconnect.subscriptions.domain.Plan;

/**
 * @param status statut effectif (une commande non réglée à temps est expirée)
 */
public record PaymentView(Payment payment, Plan plan, PaymentStatus status) {
}
