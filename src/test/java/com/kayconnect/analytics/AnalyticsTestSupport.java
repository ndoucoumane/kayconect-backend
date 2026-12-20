package com.kayconnect.analytics;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

abstract class AnalyticsTestSupport extends ApiIntegrationTest {

    protected static final String IPHONE =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148";

    protected JsonNode publishedCard(UserSummary owner) throws Exception {
        String profileId = readJson(mockMvc.perform(post("/api/v1/profiles").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("firstName", "Awa", "lastName", "Diop",
                                "phone", "+221771234567"))))
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        JsonNode card = readJson(mockMvc.perform(post("/api/v1/cards").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("profileId", profileId, "label", "Carte"))))
                .andReturn().getResponse().getContentAsString());
        mockMvc.perform(post("/api/v1/cards/{id}/publish", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk());
        return card;
    }

    /** Requête anonyme d'un visiteur (IP, user-agent et pays fourni par le CDN). */
    protected ResultActions visitor(MockHttpServletRequestBuilder request, String ip, String userAgent, String country)
            throws Exception {
        MockHttpServletRequestBuilder builder = request.header(HttpHeaders.USER_AGENT, userAgent);
        if (country != null) {
            builder.header("CF-IPCountry", country);
        }
        return mockMvc.perform(builder.with(servletRequest -> {
            servletRequest.setRemoteAddr(ip);
            return servletRequest;
        }));
    }

    protected ResultActions view(JsonNode card, String ip, String country) throws Exception {
        return visitor(get("/api/v1/public/cards/{id}", card.get("publicId").asText()), ip, IPHONE, country);
    }

    protected ResultActions event(JsonNode card, String type, String ip) throws Exception {
        return visitor(post("/api/v1/public/cards/{id}/events", card.get("publicId").asText())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("type", type))), ip, IPHONE, null);
    }

    protected static String randomIp() {
        UUID random = UUID.randomUUID();
        return "10." + (random.hashCode() & 0x7F) + "." + ((random.hashCode() >> 8) & 0xFF) + "." + ((random.hashCode() >> 16) & 0xFF);
    }
}
