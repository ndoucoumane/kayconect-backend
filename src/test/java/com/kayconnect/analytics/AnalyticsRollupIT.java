package com.kayconnect.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.analytics.application.AnalyticsRollupService;
import com.kayconnect.identity.UserSummary;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Agrégation quotidienne et purge : les indicateurs sont identiques avant et après agrégation, et
 * restent disponibles une fois les événements bruts purgés.
 */
class AnalyticsRollupIT extends AnalyticsTestSupport {

    @Autowired
    private AnalyticsRollupService rollupService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void resetRollupState() {
        jdbcTemplate.update("update analytics_rollup_state set last_rolled_day = null where id = 1");
    }

    @Test
    void rolledUpStatisticsMatchRawStatisticsAndSurviveThePurge() throws Exception {
        UserSummary owner = createActiveUser();
        JsonNode card = publishedCard(owner);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        clock.advance(Duration.ofDays(-2));
        view(card, "10.9.0.1", "SN");
        visitor(get("/p/{id}?src=qr", card.get("publicId").asText()), "10.9.0.1", IPHONE, "SN");
        clock.reset();
        clock.advance(Duration.ofDays(-1));
        view(card, "10.9.0.2", "CI");
        event(card, "PHONE_CLICK", "10.9.0.2");
        view(card, "10.9.0.2", "CI");
        clock.reset();
        view(card, "10.9.0.3", null);

        String period = "from=" + today.minusDays(5) + "&to=" + today;
        JsonNode raw = analytics(owner, card, period);
        JsonNode rawScans = scans(owner, card, period);

        rollupService.rollUpAndPurge();
        rollupService.rollUpAndPurge();

        assertThat(analytics(owner, card, period)).isEqualTo(raw);
        assertThat(scans(owner, card, period)).isEqualTo(rawScans);
        assertThat(raw.at("/totals/views").asLong()).isEqualTo(3);
        assertThat(raw.at("/excludedDuplicates").asLong()).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("select sum(events) from card_event_daily where card_id = ?::uuid",
                Long.class, card.get("id").asText())).isEqualTo(4);

        clock.advance(Duration.ofDays(400));
        rollupService.rollUpAndPurge();
        clock.reset();

        assertThat(jdbcTemplate.queryForObject("select count(*) from card_events where card_id = ?::uuid",
                Integer.class, card.get("id").asText())).isZero();
        JsonNode afterPurge = analytics(owner, card, period);
        assertThat(afterPurge.at("/totals")).isEqualTo(raw.at("/totals"));
        assertThat(afterPurge.at("/countries")).isEqualTo(raw.at("/countries"));
    }

    private JsonNode analytics(UserSummary owner, JsonNode card, String query) throws Exception {
        return readJson(mockMvc.perform(get("/api/v1/cards/" + card.get("id").asText() + "/analytics?" + query)
                        .with(as(owner)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private JsonNode scans(UserSummary owner, JsonNode card, String query) throws Exception {
        return readJson(mockMvc.perform(get("/api/v1/cards/" + card.get("id").asText() + "/scan-stats?" + query)
                        .with(as(owner)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }
}
