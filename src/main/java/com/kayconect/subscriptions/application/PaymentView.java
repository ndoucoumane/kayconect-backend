package com.kayconect.subscriptions.application;

import com.kayconect.subscriptions.domain.Payment;
import com.kayconect.subscriptions.domain.PaymentStatus;
import com.kayconect.subscriptions.domain.Plan;

/**
 * @param status statut effectif (une commande non réglée à temps est expirée)
 */
public record PaymentView(Payment payment, Plan plan, PaymentStatus status) {
}
