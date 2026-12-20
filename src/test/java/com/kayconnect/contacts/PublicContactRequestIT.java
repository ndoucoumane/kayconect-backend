package com.kayconnect.contacts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Formulaire public « échanger mes coordonnées » : consentement, anti-robot, limitation, destinataire.
 */
class PublicContactRequestIT extends ContactTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void visitorLeavesTheirDetailsToThePersonalCardOwner() throws Exception {
        UserSummary owner = createActiveUser();
        String publicId = publishedPersonalCard(owner).get("publicId").asText();

        submit(publicId, form(Map.of("message", "Rencontrés au salon, intéressé par vos services")), randomIp())
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").exists());

        JsonNode contacts = readJson(mockMvc.perform(get("/api/v1/contacts").with(as(owner)))
                .andReturn().getResponse().getContentAsString());
        assertThat(contacts.get("totalElements").asInt()).isEqualTo(1);
        JsonNode contact = contacts.at("/content/0");
        assertThat(contact.get("source").asText()).isEqualTo("CARD_FORM");
        assertThat(contact.at("/consent/origin").asText()).isEqualTo("FORM");
        assertThat(contact.at("/consent/textVersion").asText()).isEqualTo("card-form-v1");
        assertThat(contact.at("/consent/marketing").asBoolean()).isFalse();
        mockMvc.perform(get("/api/v1/contacts/{id}", contact.get("id").asText()).with(as(owner)))
                .andExpect(jsonPath("$.message").value("Rencontrés au salon, intéressé par vos services"));
        assertThat(mailer.lastSentTo(owner.email()).orElseThrow().subject()).isEqualTo("KayConnect — Nouveau contact : Ousmane Ba");
    }

    @Test
    void companyCardRequestsBecomeCompanyContactsOfTheHolder() throws Exception {
        UserSummary owner = createActiveUser();
        UserSummary holder = createActiveUser();
        UUID organizationId = createOrganization(owner);
        UUID holderMembership = addMember(owner, organizationId, holder, OrganizationRole.MEMBER);
        String profileId = readJson(mockMvc.perform(post("/api/v1/organizations/{id}/profiles", organizationId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("firstName", "A", "lastName", "B"))))
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        JsonNode card = readJson(mockMvc.perform(post("/api/v1/organizations/{id}/cards", organizationId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("profileId", profileId, "label", "Carte", "holderMembershipId", holderMembership.toString()))))
                .andReturn().getResponse().getContentAsString());
        mockMvc.perform(post("/api/v1/cards/{id}/publish", card.get("id").asText()).with(as(owner)));

        submit(card.get("publicId").asText(), form(Map.of()), randomIp()).andExpect(status().isAccepted());

        mockMvc.perform(get("/api/v1/contacts").param("organizationId", organizationId.toString()).with(as(holder)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].organizationId").value(organizationId.toString()))
                .andExpect(jsonPath("$.content[0].collectedBy").value(holder.id().toString()));
        mockMvc.perform(get("/api/v1/contacts").param("organizationId", organizationId.toString()).with(as(owner)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void consentIsMandatoryAndContactMustBeReachable() throws Exception {
        String publicId = publishedPersonalCard(createActiveUser()).get("publicId").asText();

        submit(publicId, form(Map.of("consent", false)), randomIp())
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
        Map<String, Object> unreachable = form(Map.of());
        unreachable.remove("email");
        submit(publicId, unreachable, randomIp()).andExpect(jsonPath("$.code").value("CONTACT_UNREACHABLE"));
        submit(publicId, form(Map.of("email", "pas-un-email")), randomIp()).andExpect(status().isBadRequest());
    }

    @Test
    void robotsAreSilentlyIgnoredAndSubmissionsAreRateLimited() throws Exception {
        UserSummary owner = createActiveUser();
        String publicId = publishedPersonalCard(owner).get("publicId").asText();

        submit(publicId, form(Map.of("website", "http://spam.test")), randomIp()).andExpect(status().isAccepted());
        assertThat(contactsOf(owner)).isZero();

        String ip = randomIp();
        for (int i = 0; i < 5; i++) {
            submit(publicId, form(Map.of()), ip).andExpect(status().isAccepted());
        }
        submit(publicId, form(Map.of()), ip)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
        assertThat(contactsOf(owner)).isEqualTo(5);
        assertThat(jdbcTemplate.queryForList("select submitter_hash from contacts where owner_user_id = ?", String.class,
                owner.id())).allSatisfy(hash -> assertThat(hash).matches("^[0-9a-f]{64}$").doesNotContain(ip));
    }

    @Test
    void unavailableCardsDoNotAcceptRequests() throws Exception {
        UserSummary owner = createActiveUser();
        JsonNode card = publishedPersonalCard(owner);
        mockMvc.perform(post("/api/v1/cards/{id}/suspend", card.get("id").asText()).with(as(owner)));

        submit(card.get("publicId").asText(), form(Map.of()), randomIp()).andExpect(status().isNotFound());
        submit("ZZZZZZZZZZZZ", form(Map.of()), randomIp()).andExpect(status().isNotFound());
        assertThat(contactsOf(owner)).isZero();
    }

    private int contactsOf(UserSummary owner) {
        return jdbcTemplate.queryForObject("select count(*) from contacts where owner_user_id = ?", Integer.class, owner.id());
    }

    private JsonNode publishedPersonalCard(UserSummary owner) throws Exception {
        String profileId = readJson(mockMvc.perform(post("/api/v1/profiles").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("firstName", "Awa", "lastName", "Diop"))))
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        JsonNode card = readJson(mockMvc.perform(post("/api/v1/cards").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("profileId", profileId, "label", "Carte"))))
                .andReturn().getResponse().getContentAsString());
        mockMvc.perform(post("/api/v1/cards/{id}/publish", card.get("id").asText()).with(as(owner)));
        return card;
    }

    private static Map<String, Object> form(Map<String, ?> overrides) {
        Map<String, Object> body = new HashMap<>(Map.of("firstName", "Ousmane", "lastName", "Ba",
                "email", "ousmane-" + UUID.randomUUID() + "@visiteur.sn", "company", "Atlantique BTP", "consent", true));
        body.putAll(overrides);
        return body;
    }

    private ResultActions submit(String publicId, Map<String, ?> body, String ip) throws Exception {
        return mockMvc.perform(post("/api/v1/public/cards/{id}/contact-requests", publicId)
                .contentType(MediaType.APPLICATION_JSON).content(json(body))
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                }));
    }

    private static String randomIp() {
        UUID random = UUID.randomUUID();
        return "10." + (random.hashCode() & 0x7F) + "." + ((random.hashCode() >> 8) & 0xFF) + "." + ((random.hashCode() >> 16) & 0xFF);
    }
}
