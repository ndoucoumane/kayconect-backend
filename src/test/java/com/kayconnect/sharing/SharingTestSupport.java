package com.kayconnect.sharing;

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

abstract class SharingTestSupport extends ApiIntegrationTest {

    protected static final String IPHONE =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148";
    protected static final String DESKTOP =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120 Safari/537.36";

    protected JsonNode createCard(UserSummary owner, Map<String, ?> extra) throws Exception {
        String profileId = readJson(mockMvc.perform(post("/api/v1/profiles").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "Awa", "lastName", "Diop"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        Map<String, Object> body = new java.util.HashMap<>(Map.of("profileId", profileId, "label", "Carte"));
        body.putAll(extra);
        return readJson(mockMvc.perform(post("/api/v1/cards").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    protected JsonNode publishedCard(UserSummary owner, Map<String, ?> extra) throws Exception {
        JsonNode card = createCard(owner, extra);
        mockMvc.perform(post("/api/v1/cards/{id}/publish", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk());
        return card;
    }

    /** Visite de l'URL permanente par un visiteur anonyme (IP et user-agent donnés). */
    protected ResultActions visit(String path, String ipAddress, String userAgent) throws Exception {
        MockHttpServletRequestBuilder request = get(path).header(HttpHeaders.USER_AGENT, userAgent);
        return mockMvc.perform(request.with(servletRequest -> {
            servletRequest.setRemoteAddr(ipAddress);
            return servletRequest;
        }));
    }

    protected static String randomIp() {
        UUID random = UUID.randomUUID();
        return "10." + (random.hashCode() & 0xFF) + "." + ((random.hashCode() >> 8) & 0xFF) + "."
                + ((random.hashCode() >> 16) & 0xFF);
    }
}
