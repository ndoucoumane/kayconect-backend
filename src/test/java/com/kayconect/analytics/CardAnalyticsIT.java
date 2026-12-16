package com.kayconect.analytics;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconect.identity.UserSummary;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CardAnalyticsIT extends AnalyticsTestSupport {

    private UserSummary owner;
    private JsonNode card;

    @BeforeEach
    void createCard() throws Exception {
        owner = createActiveUser();
        card = publishedCard(owner);
    }

    @Test
    void measuresViewsClicksDownloadsAndShares() throws Exception {
        String visitorA = randomIp();
        String visitorB = randomIp();
        view(card, visitorA, "SN").andExpect(status().isOk());
        view(card, visitorB, "CI").andExpect(status().isOk());
        visitor(get("/p/{id}?src=qr", card.get("publicId").asText()), visitorA, IPHONE, "SN");
        for (String type : new String[] {"PHONE_CLICK", "WHATSAPP_CLICK", "EMAIL_CLICK", "WEBSITE_CLICK", "SHARE"}) {
            event(card, type, visitorA).andExpect(status().isAccepted());
        }
        visitor(get("/api/v1/public/cards/{id}/vcard", card.get("publicId").asText()), visitorB, IPHONE, "CI")
                .andExpect(status().isOk());

        analytics().andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.views").value(2))
                .andExpect(jsonPath("$.totals.scans").value(1))
                .andExpect(jsonPath("$.totals.qrScans").value(1))
                .andExpect(jsonPath("$.totals.phoneClicks").value(1))
                .andExpect(jsonPath("$.totals.whatsappClicks").value(1))
                .andExpect(jsonPath("$.totals.emailClicks").value(1))
                .andExpect(jsonPath("$.totals.websiteClicks").value(1))
                .andExpect(jsonPath("$.totals.vcardDownloads").value(1))
                .andExpect(jsonPath("$.totals.shares").value(1))
                .andExpect(jsonPath("$.totals.clicks").value(5))
                .andExpect(jsonPath("$.totals.clickThroughRate").value(2.5))
                .andExpect(jsonPath("$.totals.uniqueViewVisitors").value(2))
                .andExpect(jsonPath("$.countries.SN").value(2))
                .andExpect(jsonPath("$.countries.CI").value(2))
                .andExpect(jsonPath("$.series", hasSize(30)))
                .andExpect(jsonPath("$.series[29].period").value(LocalDate.now(ZoneOffset.UTC).toString()))
                .andExpect(jsonPath("$.series[29].totals.views").value(2));
    }

    @Test
    void excludesRepeatedEventsAndBots() throws Exception {
        String ip = randomIp();
        view(card, ip, null);
        view(card, ip, null);
        event(card, "PHONE_CLICK", ip);
        event(card, "PHONE_CLICK", ip);
        visitor(get("/api/v1/public/cards/{id}", card.get("publicId").asText()), randomIp(), "WhatsApp/2.23.20.0 A", "XX");

        analytics()
                .andExpect(jsonPath("$.totals.views").value(1))
                .andExpect(jsonPath("$.totals.phoneClicks").value(1))
                .andExpect(jsonPath("$.excludedDuplicates").value(2))
                .andExpect(jsonPath("$.excludedBots").value(1))
                .andExpect(jsonPath("$.countries").isEmpty());
    }

    @Test
    void clientEventsAreRestrictedAndRateLimited() throws Exception {
        event(card, "VIEW", randomIp())
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("EVENT_TYPE_NOT_ALLOWED"));
        event(card, "SCAN", randomIp()).andExpect(status().isUnprocessableEntity());
        event(card, "HACK", randomIp()).andExpect(status().isBadRequest());

        String ip = randomIp();
        for (int i = 0; i < 60; i++) {
            event(card, "SHARE", ip).andExpect(status().isAccepted());
        }
        event(card, "SHARE", ip)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_EVENTS"));
    }

    @Test
    void unavailableCardsRecordNothing() throws Exception {
        mockMvc.perform(post("/api/v1/cards/{id}/suspend", card.get("id").asText()).with(as(owner)));

        event(card, "PHONE_CLICK", randomIp()).andExpect(status().isNotFound());
        view(card, randomIp(), "SN").andExpect(status().isNotFound());

        analytics().andExpect(jsonPath("$.totals.views").value(0)).andExpect(jsonPath("$.totals.phoneClicks").value(0));
    }

    @Test
    void monthlySeriesAndAccessRules() throws Exception {
        view(card, randomIp(), null);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        mockMvc.perform(get("/api/v1/cards/{id}/analytics", card.get("id").asText())
                        .param("from", today.minusDays(40).toString()).param("granularity", "MONTH").with(as(owner)))
                .andExpect(jsonPath("$.granularity").value("MONTH"))
                .andExpect(jsonPath("$.series[-1:].period").value(today.toString().substring(0, 7)))
                .andExpect(jsonPath("$.series[-1:].totals.views").value(1));
        mockMvc.perform(get("/api/v1/cards/{id}/analytics", card.get("id").asText()).with(as(createActiveUser())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/cards/{id}/analytics", card.get("id").asText())).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/cards/{id}/analytics", card.get("id").asText())
                        .param("from", today.minusDays(400).toString()).with(as(owner)))
                .andExpect(jsonPath("$.code").value("PERIOD_TOO_LONG"));
    }

    private org.springframework.test.web.servlet.ResultActions analytics() throws Exception {
        return mockMvc.perform(get("/api/v1/cards/{id}/analytics", card.get("id").asText()).with(as(owner)));
    }
}
