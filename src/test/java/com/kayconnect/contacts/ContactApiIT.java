package com.kayconnect.contacts;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class ContactApiIT extends ContactTestSupport {

    private UserSummary user;

    @BeforeEach
    void createUser() {
        user = createActiveUser();
    }

    @Test
    void recordsAPersonalContactMetInPerson() throws Exception {
        createContactRequest(user, Map.ofEntries(
                        Map.entry("firstName", "Fatou"), Map.entry("lastName", "Ndiaye"),
                        Map.entry("company", "Sonatel"), Map.entry("jobTitle", "Acheteuse"),
                        Map.entry("email", " Fatou@Client.SN "), Map.entry("phone", "+221771112233"),
                        Map.entry("category", "CLIENT"), Map.entry("metOn", "2026-12-10"),
                        Map.entry("metLocation", "Salon Dakar Digital"),
                        Map.entry("tags", List.of("Salon Dakar", "salon dakar", " BTP ")),
                        Map.entry("consentDeclared", true), Map.entry("marketingConsent", true)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.organizationId").doesNotExist())
                .andExpect(jsonPath("$.email").value("fatou@client.sn"))
                .andExpect(jsonPath("$.leadStatus").value("NEW"))
                .andExpect(jsonPath("$.source").value("MANUAL"))
                .andExpect(jsonPath("$.tags", hasSize(2)))
                .andExpect(jsonPath("$.tags[0]").value("btp"))
                .andExpect(jsonPath("$.consent.given").value(true))
                .andExpect(jsonPath("$.consent.origin").value("DECLARED"))
                .andExpect(jsonPath("$.consent.marketing").value(true));
    }

    @Test
    void rejectsIncompleteOrInvalidContacts() throws Exception {
        createContactRequest(user, Map.of("company", "Sonatel"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CONTACT_UNREACHABLE"));
        createContactRequest(user, Map.of("email", "x@y.sn"))
                .andExpect(jsonPath("$.code").value("CONTACT_IDENTITY_REQUIRED"));
        createContactRequest(user, Map.of("firstName", "A", "email", "pas-un-email", "phone", "77 11",
                        "countryCode", "ZZ", "website", "javascript:alert(1)"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(
                        org.hamcrest.Matchers.containsInAnyOrder("email", "phone", "countryCode", "website")));
        createContactRequest(user, Map.of("firstName", "A", "email", "a@b.sn", "tags", List.of("x".repeat(41))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void searchesAndFiltersContacts() throws Exception {
        createContact(user, Map.of("firstName", "Fatou", "company", "Sonatel", "tags", List.of("salon")));
        createContact(user, Map.of("firstName", "Ibrahima", "category", "PARTNER", "leadStatus", "QUALIFIED"));
        createContact(createActiveUser(), Map.of("firstName", "Fatou"));

        list(Map.of()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].firstName").value("Ibrahima"));
        list(Map.of("q", "SONA")).andExpect(jsonPath("$.content", hasSize(1)));
        list(Map.of("tag", "Salon")).andExpect(jsonPath("$.content[0].firstName").value("Fatou"));
        list(Map.of("category", "PARTNER")).andExpect(jsonPath("$.content", hasSize(1)));
        list(Map.of("status", "QUALIFIED")).andExpect(jsonPath("$.content[0].firstName").value("Ibrahima"));
        mockMvc.perform(get("/api/v1/contacts/tags").with(as(user))).andExpect(jsonPath("$[0]").value("salon"));
    }

    @Test
    void updatesContactTagsAndConsent() throws Exception {
        JsonNode contact = createContact(user, Map.of("tags", List.of("a", "b"), "consentDeclared", true));
        String id = contact.get("id").asText();

        mockMvc.perform(put("/api/v1/contacts/{id}", id).with(as(user)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "Fatou", "lastName", "Ndiaye", "email", "fatou@client.sn",
                                "leadStatus", "PROPOSAL", "tags", List.of("c")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leadStatus").value("PROPOSAL"))
                .andExpect(jsonPath("$.tags", hasSize(1)))
                .andExpect(jsonPath("$.consent.given").value(false));
    }

    @Test
    void tracksNotesInteractionsAndReminders() throws Exception {
        String id = createContact(user, Map.of()).get("id").asText();
        String noteId = readJson(mockMvc.perform(post("/api/v1/contacts/{id}/notes", id).with(as(user))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("body", "Intéressée par 50 cartes NFC"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();
        mockMvc.perform(post("/api/v1/contacts/{id}/interactions", id).with(as(user)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", "CALL", "summary", "Devis demandé"))))
                .andExpect(status().isCreated());
        Instant due = Instant.now().plus(1, ChronoUnit.HOURS);
        String reminderId = readJson(mockMvc.perform(post("/api/v1/contacts/{id}/reminders", id).with(as(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Envoyer le devis", "dueAt", due.toString()))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/v1/contacts/{id}", id).with(as(user)))
                .andExpect(jsonPath("$.notes[0].body").value("Intéressée par 50 cartes NFC"))
                .andExpect(jsonPath("$.interactions[0].type").value("CALL"))
                .andExpect(jsonPath("$.reminders[0].title").value("Envoyer le devis"));
        mockMvc.perform(get("/api/v1/contacts/reminders/due").with(as(user))).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/v1/contacts/reminders/due").param("before", due.plusSeconds(60).toString()).with(as(user)))
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(patch("/api/v1/contacts/reminders/{id}", reminderId).with(as(user))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("done", true))))
                .andExpect(jsonPath("$.doneAt").exists());
        mockMvc.perform(get("/api/v1/contacts/reminders/due").param("before", due.plusSeconds(60).toString()).with(as(user)))
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(patch("/api/v1/contacts/reminders/{id}", reminderId).with(as(createActiveUser()))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("done", false))))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/contacts/{id}/notes/{note}", id, noteId).with(as(user)))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/v1/contacts/{id}/interactions", id).with(as(user)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", "CALL", "occurredAt", Instant.now().plus(2, ChronoUnit.DAYS).toString()))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anotherUsersContactIsInvisible() throws Exception {
        String id = createContact(user, Map.of()).get("id").asText();
        UserSummary intruder = createActiveUser();

        mockMvc.perform(get("/api/v1/contacts/{id}", id).with(as(intruder))).andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/contacts/{id}", id).with(as(intruder)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "X", "email", "x@x.sn")))).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/contacts/{id}", id).with(as(intruder))).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/contacts/{id}/notes", id).with(as(intruder)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("body", "x")))).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/contacts").with(as(intruder))).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/contacts/{id}", id).with(as(user))).andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions list(Map<String, String> params) throws Exception {
        var request = get("/api/v1/contacts").with(as(user));
        params.forEach(request::param);
        return mockMvc.perform(request).andExpect(status().isOk());
    }
}
