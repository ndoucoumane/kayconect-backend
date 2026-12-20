package com.kayconnect.profiles;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconnect.identity.UserSummary;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class ProfileContentIT extends ProfileApiTestSupport {

    private UserSummary owner;
    private UUID profileId;

    @BeforeEach
    void createProfile() throws Exception {
        owner = createActiveUser();
        profileId = createProfileId(owner);
    }

    @Test
    void replacesSocialLinksInTheGivenOrder() throws Exception {
        replaceSocial(List.of(
                Map.of("platform", "LINKEDIN", "url", "https://www.linkedin.com/in/awa-diop"),
                Map.of("platform", "INSTAGRAM", "url", "https://instagram.com/awa", "visibility", "PRIVATE"),
                Map.of("platform", "OTHER", "url", "https://mastodon.social/@awa"),
                Map.of("platform", "OTHER", "url", "https://bsky.app/profile/awa")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));

        replaceSocial(List.of(Map.of("platform", "GITHUB", "url", "https://github.com/awa")))
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/v1/profiles/{id}", profileId).with(as(owner)))
                .andExpect(jsonPath("$.socialLinks", hasSize(1)))
                .andExpect(jsonPath("$.socialLinks[0].platform").value("GITHUB"))
                .andExpect(jsonPath("$.socialLinks[0].visibility").value("PUBLIC"));
    }

    @Test
    void rejectsInconsistentSocialLinks() throws Exception {
        replaceSocial(List.of(
                Map.of("platform", "LINKEDIN", "url", "https://linkedin.com/in/a"),
                Map.of("platform", "LINKEDIN", "url", "https://linkedin.com/in/b")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DUPLICATE_SOCIAL_PLATFORM"));
        replaceSocial(List.of(Map.of("platform", "LINKEDIN", "url", "https://linkedin.com.phishing.test/in/a")))
                .andExpect(jsonPath("$.code").value("SOCIAL_URL_MISMATCH"));
        replaceSocial(List.of(Map.of("platform", "OTHER", "url", "javascript:alert(1)")))
                .andExpect(status().isBadRequest());

        List<Map<String, String>> tooMany = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            tooMany.add(Map.of("platform", "OTHER", "url", "https://site" + i + ".test"));
        }
        replaceSocial(tooMany).andExpect(jsonPath("$.code").value("TOO_MANY_SOCIAL_LINKS"));

        mockMvc.perform(get("/api/v1/profiles/{id}", profileId).with(as(owner)))
                .andExpect(jsonPath("$.socialLinks", hasSize(0)));
    }

    @Test
    void managesProfessionalLinksAndPortfolio() throws Exception {
        String first = createLink(Map.of("type", "LINK", "label", "Prendre rendez-vous", "url", "https://cal.test/awa"));
        String second = createLink(Map.of("type", "PORTFOLIO", "label", "Refonte Keblink",
                "url", "https://keblink.sn/projets/refonte", "description", "Site vitrine et e-commerce",
                "visibility", "PRIVATE"));

        mockMvc.perform(get("/api/v1/profiles/{id}", profileId).with(as(owner)))
                .andExpect(jsonPath("$.links", hasSize(2)))
                .andExpect(jsonPath("$.links[0].id").value(first))
                .andExpect(jsonPath("$.links[0].position").value(0))
                .andExpect(jsonPath("$.links[1].type").value("PORTFOLIO"))
                .andExpect(jsonPath("$.links[1].visibility").value("PRIVATE"));

        mockMvc.perform(put("/api/v1/profiles/{id}/links/{link}", profileId, second).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", "PORTFOLIO", "label", "Refonte 2026",
                                "url", "https://keblink.sn/projets/refonte", "position", 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.label").value("Refonte 2026"))
                .andExpect(jsonPath("$.visibility").value("PUBLIC"));

        mockMvc.perform(delete("/api/v1/profiles/{id}/links/{link}", profileId, first).with(as(owner)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/profiles/{id}", profileId).with(as(owner)))
                .andExpect(jsonPath("$.links", hasSize(1)))
                .andExpect(jsonPath("$.links[0].label").value("Refonte 2026"));
    }

    @Test
    void rejectsInvalidLinks() throws Exception {
        mockMvc.perform(post("/api/v1/profiles/{id}/links", profileId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", "LINK", "label", "", "url", "ftp://files.test"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(
                        org.hamcrest.Matchers.containsInAnyOrder("label", "url")));
        mockMvc.perform(post("/api/v1/profiles/{id}/links", profileId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", "LINK", "label", "x", "url", "https://"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/profiles/{id}/links/{link}", profileId, UUID.randomUUID()).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("type", "LINK", "label", "x", "url", "https://x.test"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("LINK_NOT_FOUND"));
    }

    private ResultActions replaceSocial(List<? extends Map<String, ?>> links) throws Exception {
        return mockMvc.perform(put("/api/v1/profiles/{id}/social-links", profileId).with(as(owner))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("socialLinks", links))));
    }

    private String createLink(Map<String, ?> body) throws Exception {
        return readJson(mockMvc.perform(post("/api/v1/profiles/{id}/links", profileId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).get("id").asText();
    }
}
