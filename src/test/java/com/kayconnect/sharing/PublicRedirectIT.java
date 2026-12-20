package com.kayconnect.sharing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * URL permanente {@code /p/{publicId}} et alias {@code /c/{alias}} : redirection vers la page
 * publique et enregistrement des scans, sans authentification.
 */
class PublicRedirectIT extends SharingTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UserSummary owner;

    @BeforeEach
    void createOwner() throws Exception {
        owner = createProUser();
    }

    @Test
    void qrScanRedirectsToThePublicPageAndIsRecorded() throws Exception {
        JsonNode card = publishedCard(owner, Map.of());
        String publicId = card.get("publicId").asText();

        visit("/p/" + publicId + "?src=qr", "196.207.10.42", IPHONE)
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://app.kayconnect.test/cards/" + publicId))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Robots-Tag", "noindex"));

        Map<String, Object> scan = jdbcTemplate.queryForMap("select * from card_events where type = 'SCAN' and card_id = ?::uuid",
                card.get("id").asText());
        assertThat(scan).containsEntry("source", "QR").containsEntry("device_type", "MOBILE")
                .containsEntry("duplicate", false);
        assertThat(scan.values().toString()).doesNotContain("196.207.10.42").doesNotContain("iPhone");
    }

    @Test
    void sourceIsTakenFromTheUrlParameter() throws Exception {
        String alias = "redir-" + UUID.randomUUID().toString().substring(0, 8);
        JsonNode card = publishedCard(owner, Map.of("alias", alias));
        String publicId = card.get("publicId").asText();

        visit("/p/" + publicId + "?src=nfc", randomIp(), IPHONE).andExpect(status().isFound());
        visit("/p/" + publicId, randomIp(), DESKTOP).andExpect(status().isFound());
        visit("/p/" + publicId + "?src=inconnu", randomIp(), DESKTOP).andExpect(status().isFound());
        visit("/c/" + alias, randomIp(), DESKTOP)
                .andExpect(header().string("Location", "https://app.kayconnect.test/cards/" + publicId));

        assertThat(sources(card)).containsExactlyInAnyOrder("NFC", "LINK", "LINK", "LINK");
    }

    @Test
    void unavailableCardsRedirectToAGenericPageWithoutRecording() throws Exception {
        JsonNode draft = createCard(owner, Map.of());
        JsonNode suspended = publishedCard(owner, Map.of());
        mockMvc.perform(post("/api/v1/cards/{id}/suspend", suspended.get("id").asText()).with(as(owner)));
        JsonNode archived = publishedCard(owner, Map.of());
        mockMvc.perform(post("/api/v1/cards/{id}/archive", archived.get("id").asText()).with(as(owner)));

        for (String path : List.of(
                "/p/" + draft.get("publicId").asText() + "?src=qr",
                "/p/" + suspended.get("publicId").asText() + "?src=qr",
                "/p/" + archived.get("publicId").asText() + "?src=qr",
                "/p/ZZZZZZZZZZZZ?src=qr",
                "/p/court",
                "/c/alias-inconnu-" + UUID.randomUUID())) {
            visit(path, randomIp(), IPHONE)
                    .andExpect(status().isFound())
                    .andExpect(header().string("Location", "https://app.kayconnect.test/cards/unavailable"));
        }
        for (JsonNode card : List.of(draft, suspended, archived)) {
            assertThat(sources(card)).isEmpty();
        }
    }

    @Test
    void reactivatedCardIsReachableAgainOnTheSameUrl() throws Exception {
        JsonNode card = publishedCard(owner, Map.of());
        String url = "/p/" + card.get("publicId").asText() + "?src=qr";
        mockMvc.perform(post("/api/v1/cards/{id}/suspend", card.get("id").asText()).with(as(owner)));
        visit(url, randomIp(), IPHONE).andExpect(header().string("Location", "https://app.kayconnect.test/cards/unavailable"));

        mockMvc.perform(post("/api/v1/cards/{id}/reactivate", card.get("id").asText()).with(as(owner)));
        visit(url, randomIp(), IPHONE)
                .andExpect(header().string("Location", "https://app.kayconnect.test/cards/" + card.get("publicId").asText()));
    }

    @Test
    void repeatedVisitsAndLinkPreviewBotsAreFlagged() throws Exception {
        JsonNode card = publishedCard(owner, Map.of());
        String url = "/p/" + card.get("publicId").asText() + "?src=qr";
        String ip = randomIp();

        visit(url, ip, IPHONE);
        visit(url, ip, IPHONE);
        visit(url, randomIp(), "WhatsApp/2.23.20.0 A");
        clock.advance(Duration.ofMinutes(31));
        visit(url, ip, IPHONE);

        List<Map<String, Object>> scans = jdbcTemplate.queryForList(
                "select device_type, duplicate from card_events where card_id = ?::uuid order by occurred_at",
                card.get("id").asText());
        assertThat(scans).extracting(row -> row.get("device_type") + ":" + row.get("duplicate"))
                .containsExactly("MOBILE:false", "MOBILE:true", "BOT:false", "MOBILE:false");
    }

    @Test
    void onlyGetIsPublic() throws Exception {
        JsonNode card = publishedCard(owner, Map.of());
        mockMvc.perform(post("/p/{id}", card.get("publicId").asText())).andExpect(status().isUnauthorized());
    }

    private List<String> sources(JsonNode card) {
        return jdbcTemplate.queryForList("select source from card_events where type = 'SCAN' and card_id = ?::uuid", String.class,
                card.get("id").asText());
    }
}
