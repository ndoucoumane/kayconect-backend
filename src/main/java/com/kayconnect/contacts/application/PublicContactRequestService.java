package com.kayconnect.contacts.application;

import com.kayconnect.cards.CardDirectory;
import com.kayconnect.cards.CardReference;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.common.exception.TooManyRequestsException;
import com.kayconnect.common.persistence.DatabaseClock;
import com.kayconnect.contacts.domain.Contact;
import com.kayconnect.contacts.domain.ContactCategory;
import com.kayconnect.contacts.domain.ContactDetails;
import com.kayconnect.contacts.domain.LeadStatus;
import com.kayconnect.contacts.infrastructure.ContactRepository;
import com.kayconnect.identity.UserService;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.notifications.NotificationCategory;
import com.kayconnect.notifications.NotificationRequest;
import com.kayconnect.notifications.NotificationService;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Formulaire public « échanger mes coordonnées » d'une carte active. Le contact est remis au
 * propriétaire de la carte personnelle, ou à l'organisation (collecteur : titulaire) pour une carte
 * d'entreprise ; le destinataire est prévenu par email.
 *
 * <p>Protections : consentement obligatoire, champ piège contre les robots, au plus
 * {@value #MAX_REQUESTS_PER_HOUR} envois par heure et par adresse IP (empreinte HMAC, IP non stockée).
 */
@Service
public class PublicContactRequestService {

    public static final String CONSENT_TEXT_VERSION = "card-form-v1";
    static final int MAX_REQUESTS_PER_HOUR = 5;
    private static final Logger log = LoggerFactory.getLogger(PublicContactRequestService.class);

    private final CardDirectory cardDirectory;
    private final ContactRepository contactRepository;
    private final UserService userService;
    private final NotificationService notificationService;
    private final SecretKeySpec submitterKey;

    PublicContactRequestService(CardDirectory cardDirectory, ContactRepository contactRepository, UserService userService,
            NotificationService notificationService, @Value("${kayconnect.analytics.visitor-hash-secret}") String secret) {
        this.cardDirectory = cardDirectory;
        this.contactRepository = contactRepository;
        this.userService = userService;
        this.notificationService = notificationService;
        this.submitterKey = new SecretKeySpec(("contact-requests|" + secret).getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Transactional
    public void submit(String publicId, ContactRequestForm form, String ipAddress) {
        CardReference card = cardDirectory.findPubliclyVisibleByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("CARD_NOT_FOUND", "Carte introuvable ou indisponible."));
        if (form.honeypot() != null && !form.honeypot().isBlank()) {
            log.info("Ignored contact request flagged as automated on card {}", card.id());
            return;
        }
        if (!form.consent()) {
            throw new BusinessRuleException("CONSENT_REQUIRED", "Votre accord est nécessaire pour transmettre vos coordonnées.");
        }
        Instant now = DatabaseClock.now();
        String submitter = hash(ipAddress);
        if (contactRepository.countBySubmitterHashAndCreatedAtAfter(submitter, now.minus(Duration.ofHours(1)))
                >= MAX_REQUESTS_PER_HOUR) {
            throw new TooManyRequestsException("TOO_MANY_REQUESTS", "Trop d'envois. Réessayez plus tard.");
        }

        UUID collector = card.organizationOwned() ? card.holderUserId() : card.ownerUserId();
        ContactDetails details = new ContactDetails(form.firstName(), form.lastName(), form.company(), form.jobTitle(),
                form.email(), form.phone(), null, null, null, ContactCategory.PROSPECT, LeadStatus.NEW, null, null);
        Contact contact = contactRepository.saveAndFlush(Contact.fromCardForm(collector, card.ownerOrganizationId(),
                card.id(), details, blankToNull(form.message()), form.marketing(), CONSENT_TEXT_VERSION, submitter, now));
        if (collector != null) {
            notifyCollector(userService.getUser(collector), contact);
        }
    }

    private void notifyCollector(UserSummary recipient, Contact contact) {
        String fullName = Stream.of(contact.getFirstName(), contact.getLastName())
                .filter(part -> part != null).collect(Collectors.joining(" "));
        String name = fullName.isEmpty() ? contact.getCompany() : fullName;
        notificationService.enqueue(NotificationRequest.emailToUser(NotificationCategory.CONTACT, "NEW_CONTACT",
                recipient.id(), "KayConnect — Nouveau contact : " + name,
                "Bonjour " + recipient.firstName() + ",\n\n" + name
                        + " vous a laissé ses coordonnées depuis votre carte KayConnect.\n"
                        + "Retrouvez-les dans vos contacts.\n\nL'équipe KayConnect\nLe contact devient connexion."));
    }

    private String hash(String ipAddress) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(submitterKey);
            return HexFormat.of().formatHex(mac.doFinal((ipAddress == null ? "" : ipAddress).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
            throw new IllegalStateException("HMAC unavailable", ex);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
