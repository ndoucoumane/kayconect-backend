package com.kayconnect.profiles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Le profil d'un autre utilisateur est invisible : toute opération renvoie 404 et rien n'est modifié.
 */
class ProfileIsolationIT extends ProfileApiTestSupport {

    @Test
    void anotherUsersProfileCannotBeReadOrModified() throws Exception {
        UserSummary owner = createActiveUser();
        UserSummary intruder = createActiveUser();
        JsonNode profile = createProfile(owner, Map.of("phone", "+221771234567"));
        String id = profile.get("id").asText();
        UUID linkId = UUID.fromString(readJson(mockMvc.perform(post("/api/v1/profiles/{id}/links", id).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", "LINK", "label", "Site", "url", "https://keblink.sn"))))
                .andReturn().getResponse().getContentAsString()).get("id").asText());
        String body = json(Map.of("firstName", "Pirate", "lastName", "X"));

        List<MockHttpServletRequestBuilder> attempts = List.of(
                get("/api/v1/profiles/{id}", id),
                put("/api/v1/profiles/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body),
                put("/api/v1/profiles/{id}/slug", id).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("slug", "vol-" + UUID.randomUUID().toString().substring(0, 6)))),
                post("/api/v1/profiles/{id}/deactivate", id),
                put("/api/v1/profiles/{id}/social-links", id).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("socialLinks", List.of()))),
                put("/api/v1/profiles/{id}/links/{link}", id, linkId).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", "LINK", "label", "Piraté", "url", "https://evil.test"))),
                delete("/api/v1/profiles/{id}/links/{link}", id, linkId),
                multipart(HttpMethod.PUT, "/api/v1/profiles/{id}/photo", id)
                        .file(new MockMultipartFile("file", "x.png", "image/png", png())),
                multipart("/api/v1/profiles/{id}/documents", id)
                        .file(new MockMultipartFile("file", "x.pdf", "application/pdf", pdf())),
                delete("/api/v1/profiles/{id}/photo", id));

        for (MockHttpServletRequestBuilder attempt : attempts) {
            mockMvc.perform(attempt.with(as(intruder)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"));
        }

        mockMvc.perform(get("/api/v1/profiles/{id}", id).with(as(owner)))
                .andExpect(jsonPath("$.firstName").value("Awa"))
                .andExpect(jsonPath("$.slug").value(profile.get("slug").asText()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.links[0].label").value("Site"))
                .andExpect(jsonPath("$.photo").doesNotExist())
                .andExpect(jsonPath("$.documents").isEmpty());
        mockMvc.perform(get("/api/v1/profiles").with(as(intruder)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void linkOfAnotherProfileCannotBeSubstituted() throws Exception {
        UserSummary user = createActiveUser();
        UUID mine = createProfileId(user);
        UserSummary otherOwner = createActiveUser();
        UUID otherProfile = createProfileId(otherOwner);
        String othersLink = readJson(mockMvc.perform(post("/api/v1/profiles/{id}/links", otherProfile)
                        .with(as(otherOwner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", "LINK", "label", "Agenda", "url", "https://agenda.test"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(delete("/api/v1/profiles/{id}/links/{link}", mine, othersLink).with(as(user)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("LINK_NOT_FOUND"));
        mockMvc.perform(put("/api/v1/profiles/{id}/links/{link}", mine, othersLink).with(as(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", "LINK", "label", "Piraté", "url", "https://evil.test"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/profiles/{id}", otherProfile).with(as(otherOwner)))
                .andExpect(jsonPath("$.links[0].label").value("Agenda"));
    }
}
