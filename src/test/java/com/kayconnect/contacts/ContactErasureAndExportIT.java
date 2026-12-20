package com.kayconnect.contacts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconnect.identity.UserSummary;
import ezvcard.VCard;
import ezvcard.io.text.VCardReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

class ContactErasureAndExportIT extends ContactTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void erasureRemovesAllPersonalDataAndKeepsAnAnonymousTrace() throws Exception {
        UserSummary user = createActiveUser();
        String id = createContact(user, Map.of("firstName", "Aminata", "tags", List.of("vip"))).get("id").asText();
        mockMvc.perform(post("/api/v1/contacts/{id}/notes", id).with(as(user)).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("body", "Note confidentielle"))));
        mockMvc.perform(post("/api/v1/contacts/{id}/interactions", id).with(as(user)).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("type", "MEETING"))));
        mockMvc.perform(post("/api/v1/contacts/{id}/reminders", id).with(as(user)).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("title", "x", "dueAt", Instant.now().toString()))));

        mockMvc.perform(delete("/api/v1/contacts/{id}", id).with(as(user))).andExpect(status().isNoContent());

        for (String table : List.of("contacts where id", "contact_tags where contact_id", "contact_notes where contact_id",
                "contact_interactions where contact_id", "contact_reminders where contact_id")) {
            assertThat(jdbcTemplate.queryForObject("select count(*) from " + table + " = ?::uuid", Integer.class, id))
                    .as(table).isZero();
        }
        Map<String, Object> trace = jdbcTemplate.queryForMap("select * from contact_erasures where contact_id = ?::uuid", id);
        assertThat(trace.get("erased_by").toString()).isEqualTo(user.id().toString());
        assertThat(trace.toString()).doesNotContain("Aminata").doesNotContain("@");
        mockMvc.perform(get("/api/v1/contacts/{id}", id).with(as(user))).andExpect(status().isNotFound());
    }

    @Test
    void exportsVisibleContactsAsSafeCsvAndVCards() throws Exception {
        UserSummary user = createActiveUser();
        createContact(user, Map.of("firstName", "=HYPERLINK(\"http://evil\")", "lastName", "Diop; Fall",
                "company", "Keblink", "tags", List.of("salon", "vip")));
        createContact(user, Map.of("firstName", "Ibrahima", "lastName", "Sow"));
        createContact(createActiveUser(), Map.of("firstName", "Étranger"));

        String csv = new String(mockMvc.perform(get("/api/v1/contacts/export.csv").with(as(user)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"contacts-kayconnect.csv\""))
                .andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿Prénom;Nom;Entreprise");
        assertThat(csv.split("\r\n")).hasSize(3);
        assertThat(csv).contains("\"'=HYPERLINK(\"\"http://evil\"\")\";\"Diop; Fall\";Keblink")
                .contains("salon, vip").doesNotContain("Étranger");

        byte[] vcf = mockMvc.perform(get("/api/v1/contacts/export.vcf").with(as(user)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        try (VCardReader reader = new VCardReader(new String(vcf, StandardCharsets.UTF_8))) {
            List<VCard> cards = reader.readAll();
            assertThat(cards).hasSize(2);
            assertThat(cards).anySatisfy(card -> assertThat(card.getFormattedName().getValue()).isEqualTo("Ibrahima Sow"));
        }
    }
}
