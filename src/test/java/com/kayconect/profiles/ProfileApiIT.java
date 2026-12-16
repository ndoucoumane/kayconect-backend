package com.kayconect.profiles;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconect.identity.UserStatus;
import com.kayconect.identity.UserSummary;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class ProfileApiIT extends ProfileApiTestSupport {

    @Test
    void createsAProfileWithGeneratedSlugAndDefaultVisibility() throws Exception {
        UserSummary owner = createActiveUser();
        Map<String, Object> body = new HashMap<>();
        body.put("firstName", "Aïssatou");
        body.put("lastName", "N'Diaye");
        body.put("jobTitle", "Directrice commerciale");
        body.put("companyName", "Keblink Digital");
        body.put("industry", "Services numériques");
        body.put("bio", "Vingt ans d'expérience dans la vente B2B.");
        body.put("phone", "+221771234567");
        body.put("whatsapp", "+221771234567");
        body.put("professionalEmail", "Awa@Keblink.SN");
        body.put("website", "https://keblink.sn");
        body.put("addressLine", "Rue 10, Point E");
        body.put("city", "Dakar");
        body.put("countryCode", "SN");

        createProfileRequest(owner, body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value(matchesPattern("^aissatou-n-diaye(-[a-z0-9]{6})?$")))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.organizationId").doesNotExist())
                .andExpect(jsonPath("$.professionalEmail").value("awa@keblink.sn"))
                .andExpect(jsonPath("$.contactVisibility.phone").value("PUBLIC"))
                .andExpect(jsonPath("$.contactVisibility.address").value("PRIVATE"))
                .andExpect(jsonPath("$.socialLinks", hasSize(0)))
                .andExpect(jsonPath("$.links", hasSize(0)))
                .andExpect(jsonPath("$.documents", hasSize(0)))
                .andExpect(jsonPath("$.photo").doesNotExist());
    }

    @Test
    void explicitSlugIsValidatedAndUnique() throws Exception {
        UserSummary owner = createActiveUser();
        String slug = "awa-" + UUID.randomUUID().toString().substring(0, 8);
        createProfile(owner, Map.of("slug", slug));

        createProfileRequest(createActiveUser(), Map.of("firstName", "A", "lastName", "B", "slug", slug))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLUG_ALREADY_USED"));
        createProfileRequest(owner, Map.of("firstName", "A", "lastName", "B", "slug", "admin"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SLUG_RESERVED"));
        createProfileRequest(owner, Map.of("firstName", "A", "lastName", "B", "slug", "Pas Valide"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SLUG_INVALID"));
    }

    @Test
    void numberOfProfilesIsLimitedPerUser() throws Exception {
        UserSummary owner = createActiveUser();
        for (int i = 0; i < 3; i++) {
            createProfileId(owner);
        }

        createProfileRequest(owner, Map.of("firstName", "Awa", "lastName", "Diop"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PROFILE_QUOTA_EXCEEDED"));
        createProfileId(createActiveUser());
    }

    @Test
    void inactiveAccountCannotCreateProfiles() throws Exception {
        createProfileRequest(createUser(UserStatus.PENDING_VERIFICATION), Map.of("firstName", "A", "lastName", "B"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_ACTIVE"));
    }

    @Test
    void rejectsInvalidData() throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("firstName", "");
        body.put("phone", "77 123 45 67");
        body.put("professionalEmail", "pas-un-email");
        body.put("website", "javascript:alert(1)");
        body.put("countryCode", "ZZ");
        body.put("bio", "x".repeat(2001));
        createProfileRequest(createActiveUser(), body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(org.hamcrest.Matchers.containsInAnyOrder(
                        "firstName", "lastName", "phone", "professionalEmail", "website", "countryCode", "bio")));
    }

    @Test
    void updatesInformationAndVisibility() throws Exception {
        UserSummary owner = createActiveUser();
        UUID profileId = createProfileId(owner);

        mockMvc.perform(put("/api/v1/profiles/{id}", profileId).with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "Awa", "lastName", "Fall", "phone", "+221781112233",
                                "contactVisibility", Map.of("phone", "PRIVATE", "address", "PUBLIC")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Fall"))
                .andExpect(jsonPath("$.contactVisibility.phone").value("PRIVATE"))
                .andExpect(jsonPath("$.contactVisibility.email").value("PUBLIC"))
                .andExpect(jsonPath("$.contactVisibility.address").value("PUBLIC"));
    }

    @Test
    void listsMyProfilesWithStatusFilter() throws Exception {
        UserSummary owner = createActiveUser();
        UUID first = createProfileId(owner);
        UUID second = createProfileId(owner);
        mockMvc.perform(post("/api/v1/profiles/{id}/deactivate", second).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        mockMvc.perform(get("/api/v1/profiles").with(as(owner)))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(first.toString()));
        mockMvc.perform(get("/api/v1/profiles").param("status", "INACTIVE").with(as(owner)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(second.toString()));

        mockMvc.perform(post("/api/v1/profiles/{id}/activate", second).with(as(owner)))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void slugCanBeChangedWhenAvailable() throws Exception {
        UserSummary owner = createActiveUser();
        JsonNode profile = createProfile(owner, Map.of());
        JsonNode other = createProfile(createActiveUser(), Map.of());
        String newSlug = "awa-pro-" + UUID.randomUUID().toString().substring(0, 6);

        availability(owner, newSlug).andExpect(jsonPath("$.available").value(true));
        availability(owner, other.get("slug").asText())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reason").value("TAKEN"));
        availability(owner, "support").andExpect(jsonPath("$.reason").value("RESERVED"));
        availability(owner, "a").andExpect(jsonPath("$.reason").value("INVALID_FORMAT"));

        changeSlug(owner, profile.get("id").asText(), newSlug)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value(newSlug));
        changeSlug(owner, profile.get("id").asText(), other.get("slug").asText())
                .andExpect(status().isConflict());
        changeSlug(owner, profile.get("id").asText(), newSlug).andExpect(status().isOk());
        availability(owner, profile.get("slug").asText()).andExpect(jsonPath("$.available").value(true));
    }

    private org.springframework.test.web.servlet.ResultActions availability(UserSummary user, String slug)
            throws Exception {
        return mockMvc.perform(get("/api/v1/profiles/slug-availability").param("slug", slug).with(as(user)))
                .andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions changeSlug(UserSummary user, String id, String slug)
            throws Exception {
        return mockMvc.perform(put("/api/v1/profiles/{id}/slug", id).with(as(user))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("slug", slug))));
    }
}
