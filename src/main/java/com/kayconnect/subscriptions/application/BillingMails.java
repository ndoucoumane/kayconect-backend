package com.kayconnect.subscriptions.application;

import com.kayconnect.common.text.Amounts;
import com.kayconnect.organizations.OrganizationBranding;
import com.kayconnect.organizations.OrganizationDirectory;
import com.kayconnect.subscriptions.domain.BillingSubject;
import com.kayconnect.subscriptions.domain.Payment;
import com.kayconnect.subscriptions.domain.Plan;
import com.kayconnect.subscriptions.domain.Subscription;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Rédaction des emails d'abonnement (texte brut).
 */
@Component
class BillingMails {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)
            .withZone(ZoneOffset.UTC);
    private static final String SIGNATURE = "\n\nL'équipe KayConnect\nLe contact devient connexion.";

    private final OrganizationDirectory organizationDirectory;
    private final String frontendBaseUrl;

    BillingMails(OrganizationDirectory organizationDirectory, @Value("${kayconnect.frontend.base-url}") String frontendBaseUrl) {
        this.organizationDirectory = organizationDirectory;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/")
                ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
                : frontendBaseUrl;
    }

    BillingMail paymentInstructions(Payment payment, Plan plan) {
        return new BillingMail("PAYMENT_INSTRUCTIONS", payment.getRequestedBy(), "KayConnect — Commande " + payment.getReference(),
                "Bonjour,\n\nVotre commande de l'offre « " + plan.getName() + " »" + holder(payment.subject())
                        + " est enregistrée sous la référence " + payment.getReference() + ".\n\n"
                        + "Montant à régler : " + Amounts.format(payment.getAmount()) + " " + payment.getCurrency()
                        + " (avant le " + DATE.format(payment.getExpiresAt()) + ").\n\n"
                        + payment.getInstructions() + SIGNATURE);
    }

    /** Règlement manuel attendu : l'exploitation devra le constater à réception. */
    OperationsMail manualPaymentPending(Payment payment, Plan plan) {
        return new OperationsMail("MANUAL_PAYMENT_PENDING", "KayConnect — Règlement attendu " + payment.getReference(),
                "Commande d'abonnement « " + plan.getName() + " »" + holder(payment.subject()) + " : "
                        + Amounts.format(payment.getAmount()) + " " + payment.getCurrency() + ", référence "
                        + payment.getReference() + ", à régler avant le " + DATE.format(payment.getExpiresAt())
                        + ".\n\nÀ confirmer dans l'administration dès réception du règlement.");
    }

    BillingMail activated(Subscription subscription, Plan plan) {
        return new BillingMail("SUBSCRIPTION_ACTIVATED", subscription.getBillingUserId(), "KayConnect — Offre " + plan.getName() + " activée",
                "Bonjour,\n\nVotre paiement a bien été reçu : l'offre « " + plan.getName() + " »"
                        + holder(subscription.subject()) + " est active jusqu'au "
                        + DATE.format(subscription.getCurrentPeriodEnd()) + ".\n\nMerci de votre confiance." + SIGNATURE);
    }

    BillingMail refunded(Payment payment, Plan plan) {
        return new BillingMail("SUBSCRIPTION_REFUNDED", payment.getRequestedBy(),
                "KayConnect — Remboursement " + payment.getReference(),
                "Bonjour,\n\nVotre paiement de l'offre « " + plan.getName() + " »" + holder(payment.subject())
                        + " (" + Amounts.format(payment.getAmount()) + " " + payment.getCurrency() + ", référence "
                        + payment.getReference() + ") a été remboursé. L'avoir correspondant est disponible dans "
                        + "vos factures.\n\nGérer votre offre :\n\n" + billingUrl(payment.subject()) + SIGNATURE);
    }

    BillingMail renewalReminder(Subscription subscription, Plan plan) {
        if (subscription.isTrial()) {
            return new BillingMail("TRIAL_ENDING", subscription.getBillingUserId(), "KayConnect — Votre essai se termine bientôt",
                    "Bonjour,\n\nL'essai gratuit de l'offre « " + plan.getName() + " »" + holder(subscription.subject())
                            + " se termine le " + DATE.format(subscription.getCurrentPeriodEnd()) + ".\n\n"
                            + "Pour conserver ses avantages, souscrivez-la :\n\n" + billingUrl(subscription.subject())
                            + SIGNATURE);
        }
        return new BillingMail("RENEWAL_REMINDER", subscription.getBillingUserId(), "KayConnect — Votre offre arrive à échéance",
                "Bonjour,\n\nL'offre « " + plan.getName() + " »" + holder(subscription.subject())
                        + " arrive à échéance le " + DATE.format(subscription.getCurrentPeriodEnd()) + ".\n\n"
                        + "Pour la renouveler, ouvrez :\n\n" + billingUrl(subscription.subject()) + SIGNATURE);
    }

    BillingMail ended(Subscription subscription, Plan plan) {
        String what = subscription.isTrial() ? "L'essai gratuit de l'offre « " : "L'offre « ";
        return new BillingMail(subscription.isTrial() ? "TRIAL_ENDED" : "SUBSCRIPTION_ENDED",
                subscription.getBillingUserId(),
                (subscription.isTrial() ? "KayConnect — Fin de votre essai " : "KayConnect — Fin de votre offre ")
                        + plan.getName(),
                "Bonjour,\n\n" + what + plan.getName() + " »" + holder(subscription.subject())
                        + " a pris fin : les limites de l'offre gratuite s'appliquent désormais. Vos profils, cartes "
                        + "et contacts sont conservés, mais vous ne pouvez plus en créer au-delà de ces limites.\n\n"
                        + "Pour souscrire de nouveau, ouvrez :\n\n" + billingUrl(subscription.subject()) + SIGNATURE);
    }

    private String holder(BillingSubject subject) {
        if (subject.organizationId() == null) {
            return "";
        }
        return organizationDirectory.findActiveBranding(subject.organizationId())
                .map(OrganizationBranding::name)
                .map(name -> " de « " + name + " »")
                .orElse(" de votre organisation");
    }

    private String billingUrl(BillingSubject subject) {
        return subject.organizationId() == null
                ? frontendBaseUrl + "/billing"
                : frontendBaseUrl + "/organizations/" + subject.organizationId() + "/billing";
    }
}
