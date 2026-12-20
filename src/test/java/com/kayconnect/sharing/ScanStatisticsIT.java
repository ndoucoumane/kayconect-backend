package com.kayconnect.sharing;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ScanStatisticsIT extends SharingTestSupport {

    private UserSummary owner;
    private JsonNode card;
    private String url;

    @BeforeEach
    void createPublishedCard() throws Exception {
        owner = createActiveUser();
        card = publishedCard(owner, Map.of());
        url = "/p/" + card.get("publicId").asText();
    }

    @Test
    void aggregatesScansBySourceExcludingBotsAndDuplicates() throws Exception {
        LocalDate yesterday = LocalDate.now(ZoneOffset.UTC).minusDays(1);
        clock.advance(Duration.ofDays(-1));
        visit(url + "?src=qr", "10.1.0.1", IPHONE);
        visit(url + "?src=qr", "10.1.0.2", IPHONE);
        clock.reset();
        String returning = "10.1.0.1";
        visit(url + "?src=qr", returning, IPHONE);
        visit(url + "?src=qr", returning, IPHONE);
        visit(url + "?src=nfc", "10.1.0.3", IPHONE);
        visit(url, "10.1.0.4", DESKTOP);
        visit(url, "10.1.0.5", "facebookexternalhit/1.1");

        mockMvc.perform(get("/api/v1/cards/{id}/scan-stats", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalScans").value(5))
                .andExpect(jsonPath("$.qrScans").value(3))
                .andExpect(jsonPath("$.nfcScans").value(1))
                .andExpect(jsonPath("$.linkVisits").value(1))
                .andExpect(jsonPath("$.uniqueDailyVisitors").value(5))
                .andExpect(jsonPath("$.excludedBots").value(1))
                .andExpect(jsonPath("$.excludedDuplicates").value(1))
                .andExpect(jsonPath("$.lastScanAt").exists())
                .andExpect(jsonPath("$.daily", hasSize(30)))
                .andExpect(jsonPath("$.daily[28].date").value(yesterday.toString()))
                .andExpect(jsonPath("$.daily[28].qr").value(2))
                .andExpect(jsonPath("$.daily[29].scans").value(3))
                .andExpect(jsonPath("$.daily[29].uniqueVisitors").value(3))
                .andExpect(jsonPath("$.daily[0].scans").value(0));
    }

    @Test
    void periodCanBeChosenAndIsValidated() throws Exception {
        visit(url + "?src=qr", "10.2.0.1", IPHONE);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        String id = card.get("id").asText();

        mockMvc.perform(get("/api/v1/cards/{id}/scan-stats", id).param("from", today.toString())
                        .param("to", today.toString()).with(as(owner)))
                .andExpect(jsonPath("$.daily", hasSize(1)))
                .andExpect(jsonPath("$.totalScans").value(1));
        mockMvc.perform(get("/api/v1/cards/{id}/scan-stats", id).param("from", today.minusDays(10).toString())
                        .param("to", today.minusDays(5).toString()).with(as(owner)))
                .andExpect(jsonPath("$.totalScans").value(0));
        mockMvc.perform(get("/api/v1/cards/{id}/scan-stats", id).param("from", today.toString())
                        .param("to", today.minusDays(1).toString()).with(as(owner)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
        mockMvc.perform(get("/api/v1/cards/{id}/scan-stats", id).param("from", today.minusDays(400).toString())
                        .with(as(owner)))
                .andExpect(jsonPath("$.code").value("PERIOD_TOO_LONG"));
        mockMvc.perform(get("/api/v1/cards/{id}/scan-stats", id).param("from", "16/12/2026").with(as(owner)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void statisticsRemainAvailableForArchivedCards() throws Exception {
        visit(url + "?src=qr", "10.3.0.1", IPHONE);
        mockMvc.perform(post("/api/v1/cards/{id}/archive", card.get("id").asText()).with(as(owner)));
        visit(url + "?src=qr", "10.3.0.2", IPHONE);

        mockMvc.perform(get("/api/v1/cards/{id}/scan-stats", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalScans").value(1));
    }
}
