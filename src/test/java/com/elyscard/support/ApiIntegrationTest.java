package com.elyscard.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.elyscard.authentication.application.AccountEmail;
import com.elyscard.authorization.OrganizationRole;
import com.elyscard.common.security.AuthenticatedUser;
import com.elyscard.identity.CreateUserCommand;
import com.elyscard.identity.PlatformRole;
import com.elyscard.identity.UserService;
import com.elyscard.identity.UserStatus;
import com.elyscard.identity.UserSummary;
import com.elyscard.subscriptions.application.PaymentAdminService;
import com.elyscard.subscriptions.application.PaymentView;
import com.elyscard.subscriptions.application.SubscriptionService;
import com.elyscard.subscriptions.domain.BillingPeriod;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Outillage des tests d'API : création d'utilisateurs, authentification simulée par le principal
 * applicatif (le JWT n'arrive qu'au lot 2) et raccourcis pour les organisations et les membres.
 * Chaque test crée ses propres données (emails uniques) : aucun nettoyage n'est nécessaire.
 */
public abstract class ApiIntegrationTest extends AbstractIntegrationTest {

    protected static final String PASSWORD = "Un-mot-de-passe-solide-42";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected UserService userService;

    @Autowired
    protected MutableClock clock;

    @Autowired
    protected CapturingAccountEmailSender mailbox;

    @Autowired
    protected CapturingMailer mailer;

    @Autowired
    protected SubscriptionService subscriptionService;

    @Autowired
    protected PaymentAdminService paymentAdminService;

    @AfterEach
    void resetClock() {
        clock.reset();
    }

    protected static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@elyscard.test";
    }

    protected static String uniqueName(String prefix) {
        return prefix + " " + UUID.randomUUID().toString().substring(0, 8);
    }

    protected UserSummary createUser(UserStatus status) {
        UserSummary user = userService.createUser(new CreateUserCommand(uniqueEmail(), "Awa", "Diop", null, null));
        return status == user.status() ? user : userService.changeStatus(user.id(), status);
    }

    protected UserSummary createActiveUser() {
        return createUser(UserStatus.ACTIVE);
    }

    /** Utilisateur actif abonné à l'offre Pro (3 profils, 5 cartes, modèles premium, statistiques complètes). */
    protected UserSummary createProUser() throws Exception {
        UserSummary user = createActiveUser();
        subscribe(user, null, "PRO", null);
        return user;
    }

    /**
     * Commande puis paiement confirmé par l'administration (prestataire manuel), comme en production.
     *
     * @param organizationId {@code null} : offre personnelle de {@code actor}, souscrite à l'année (seule période
     *                       des offres personnelles)
     */
    protected void subscribe(UserSummary actor, UUID organizationId, String planCode, Integer seats) throws Exception {
        BillingPeriod period = organizationId == null ? BillingPeriod.YEARLY : BillingPeriod.MONTHLY;
        PaymentView payment = runAs(actor,
                () -> subscriptionService.checkout(organizationId, planCode, period, seats, null));
        UserSummary admin = userService.changePlatformRole(createActiveUser().id(), PlatformRole.SUPER_ADMIN);
        runAs(admin, () -> paymentAdminService.confirm(payment.payment().getId(), null));
    }

    protected static RequestPostProcessor as(UserSummary user) {
        return authentication(new UsernamePasswordAuthenticationToken(new AuthenticatedUser(user.id()), null, List.of()));
    }

    /** Exécute un appel de service direct avec l'utilisateur donné comme principal courant. */
    protected static <T> T runAs(UserSummary user, Callable<T> action) throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new AuthenticatedUser(user.id()), null, List.of()));
        try {
            return action.call();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /** Inscription via l'API ; le compte reste en attente de vérification. */
    protected UserSummary register(String email) throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", PASSWORD, "firstName", "Awa", "lastName", "Diop"))))
                .andExpect(status().isAccepted());
        return userService.findByEmail(email).orElseThrow();
    }

    /** Inscription puis vérification de l'email via le lien reçu : compte actif. */
    protected UserSummary registerVerified() throws Exception {
        String email = uniqueEmail();
        register(email);
        AccountEmail verification = mailbox.lastSentTo(email, AccountEmail.Type.EMAIL_VERIFICATION).orElseThrow();
        mockMvc.perform(post("/api/v1/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("token", CapturingAccountEmailSender.tokenOf(verification)))))
                .andExpect(status().isNoContent());
        return userService.findByEmail(email).orElseThrow();
    }

    /** Connexion réussie : renvoie la réponse JSON (accessToken, refreshToken...). */
    protected JsonNode login(String email, String password) throws Exception {
        return readJson(mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    protected static RequestPostProcessor bearer(String accessToken) {
        return request -> {
            request.addHeader("Authorization", "Bearer " + accessToken);
            return request;
        };
    }

    protected static RequestPostProcessor bearer(JsonNode tokens) {
        return bearer(tokens.get("accessToken").asText());
    }

    protected String json(Object body) throws Exception {
        return objectMapper.writeValueAsString(body);
    }

    protected JsonNode readJson(String content) throws Exception {
        return objectMapper.readTree(content);
    }

    /**
     * Organisation abonnée à l'offre Business (20 sièges) : les tests de fonctionnalités ne butent pas
     * sur les limites de l'offre gratuite (voir {@link #createFreeOrganization}).
     */
    protected UUID createOrganization(UserSummary owner) throws Exception {
        UUID organizationId = createFreeOrganization(owner);
        subscribe(owner, organizationId, "BUSINESS", 20);
        return organizationId;
    }

    /** Organisation sur l'offre gratuite (3 sièges, 2 profils et 3 cartes d'entreprise). */
    protected UUID createFreeOrganization(UserSummary owner) throws Exception {
        String response = mockMvc.perform(post("/api/v1/organizations").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", uniqueName("Org")))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(readJson(response).get("id").asText());
    }

    /**
     * Fait entrer {@code member} dans l'organisation par le seul chemin possible : invitation par
     * {@code actor}, puis acceptation par le membre. Renvoie l'identifiant du membership.
     */
    protected UUID addMember(UserSummary actor, UUID organizationId, UserSummary member, OrganizationRole role)
            throws Exception {
        String invitationId = invite(actor, organizationId, member.email(), role).get("id").asText();
        mockMvc.perform(post("/api/v1/invitations/{id}/accept", invitationId).with(as(member)))
                .andExpect(status().isOk());
        String members = mockMvc.perform(get("/api/v1/organizations/{id}/members", organizationId)
                        .param("size", "100").with(as(actor)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        for (JsonNode node : readJson(members).get("content")) {
            if (node.get("userId").asText().equals(member.id().toString())) {
                return UUID.fromString(node.get("membershipId").asText());
            }
        }
        throw new IllegalStateException("Membership not found after acceptance");
    }

    protected JsonNode invite(UserSummary actor, UUID organizationId, String email, OrganizationRole role)
            throws Exception {
        return readJson(mockMvc.perform(post("/api/v1/organizations/{id}/invitations", organizationId).with(as(actor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "role", role.name()))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }
}
