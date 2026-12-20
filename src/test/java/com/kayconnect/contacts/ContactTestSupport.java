package com.kayconnect.contacts;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

abstract class ContactTestSupport extends ApiIntegrationTest {

    protected ResultActions createContactRequest(UserSummary user, Map<String, ?> body) throws Exception {
        return mockMvc.perform(post("/api/v1/contacts").with(as(user))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    protected JsonNode createContact(UserSummary user, Map<String, ?> extra) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("firstName", "Fatou", "lastName", "Ndiaye",
                "email", "fatou-" + System.nanoTime() + "@client.sn"));
        body.putAll(extra);
        return readJson(createContactRequest(user, body)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }
}
