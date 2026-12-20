package com.kayconnect.publicpage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class PublicPageIT extends PublicPageTestSupport {

    @Test
    void showsThePublicProfileWithReadyToUseActions() throws Exception {
        Fixture fixture = fullProfileWithPublishedCard(Map.of());
        uploadPhoto(fixture, "photo.png", png(8, false));

        JsonNode page = readJson(mockMvc.perform(get("/api/v1/public/cards/{id}", fixture.publicId()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.headline").value("Solutions digitales"))
                .andExpect(jsonPath("$.permanentUrl").value("https://kayconnect.test/p/" + fixture.publicId()))
                .andExpect(jsonPath("$.profile.fullName").value("Aïssatou N'Diaye"))
                .andExpect(jsonPath("$.profile.jobTitle").value("Directrice commerciale"))
                .andExpect(jsonPath("$.profile.phone").value("+221771234567"))
                .andExpect(jsonPath("$.profile.email").value("awa@keblink.sn"))
                .andExpect(jsonPath("$.profile.address.city").value("Dakar"))
                .andExpect(jsonPath("$.profile.address.line").doesNotExist())
                .andExpect(jsonPath("$.profile.socialLinks", hasSize(1)))
                .andExpect(jsonPath("$.profile.socialLinks[0].platform").value("LINKEDIN"))
                .andExpect(jsonPath("$.profile.links", hasSize(1)))
                .andExpect(jsonPath("$.profile.links[0].label").value("Refonte Keblink"))
                .andExpect(jsonPath("$.profile.documents", hasSize(1)))
                .andExpect(jsonPath("$.profile.documents[0].title").value("plaquette.pdf"))
                .andExpect(jsonPath("$.actions.call").value("tel:+221771234567"))
                .andExpect(jsonPath("$.actions.whatsapp").value("https://wa.me/221781112233"))
                .andExpect(jsonPath("$.actions.email").value("mailto:awa@keblink.sn"))
                .andExpect(jsonPath("$.actions.website").value("https://keblink.sn"))
                .andExpect(jsonPath("$.actions.vcard").value("/api/v1/public/cards/" + fixture.publicId() + "/vcard"))
                .andExpect(jsonPath("$.actions.share").value("https://kayconnect.test/p/" + fixture.publicId()))
                .andReturn().getResponse().getContentAsString());

        HttpClient http = HttpClient.newHttpClient();
        assertThat(http.send(HttpRequest.newBuilder(URI.create(page.at("/profile/photoUrl").asText())).build(),
                HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(200);
        assertThat(http.send(HttpRequest.newBuilder(URI.create(page.at("/profile/documents/0/url").asText())).build(),
                HttpResponse.BodyHandlers.ofString()).body()).contains("plaquette.pdf");
    }

    @Test
    void neverExposesPrivateDataOrInternalIdentifiers() throws Exception {
        Fixture fixture = fullProfileWithPublishedCard(Map.of(
                "phone", "PRIVATE", "whatsapp", "PRIVATE", "email", "PRIVATE", "website", "PRIVATE", "address", "PRIVATE"));

        String body = mockMvc.perform(get("/api/v1/public/cards/{id}", fixture.publicId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.phone").doesNotExist())
                .andExpect(jsonPath("$.actions.call").doesNotExist())
                .andExpect(jsonPath("$.actions.whatsapp").doesNotExist())
                .andExpect(jsonPath("$.actions.email").doesNotExist())
                .andExpect(jsonPath("$.actions.vcard").exists())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("+221771234567", "+221781112233", "awa@keblink.sn", "keblink.sn\"",
                "Rue 10", "instagram", "Agenda privé", "tarifs-internes", "Carte interne",
                fixture.owner().id().toString(), fixture.profileId(), fixture.cardId(), fixture.owner().email());
    }

    @Test
    void profileChangesAppearImmediatelyOnTheSameUrl() throws Exception {
        Fixture fixture = fullProfileWithPublishedCard(Map.of());

        mockMvc.perform(put("/api/v1/profiles/{id}", fixture.profileId()).with(as(fixture.owner()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "Awa", "lastName", "Fall", "jobTitle", "Directrice générale"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/public/cards/{id}", fixture.publicId()))
                .andExpect(jsonPath("$.profile.fullName").value("Awa Fall"))
                .andExpect(jsonPath("$.profile.jobTitle").value("Directrice générale"))
                .andExpect(jsonPath("$.profile.phone").doesNotExist());
    }

    @Test
    void aliasGivesTheSameContent() throws Exception {
        Fixture fixture = fullProfileWithPublishedCard(Map.of());
        String alias = "page-" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(put("/api/v1/cards/{id}/alias", fixture.cardId()).with(as(fixture.owner()))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("alias", alias))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/public/cards/alias/{alias}", alias))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicId").value(fixture.publicId()))
                .andExpect(jsonPath("$.aliasUrl").value("https://kayconnect.test/c/" + alias))
                .andExpect(jsonPath("$.profile.fullName").value("Aïssatou N'Diaye"));
    }

    @Test
    void unavailableCardsExposeNothing() throws Exception {
        Fixture suspended = fullProfileWithPublishedCard(Map.of());
        mockMvc.perform(post("/api/v1/cards/{id}/suspend", suspended.cardId()).with(as(suspended.owner())));
        Fixture inactiveProfile = fullProfileWithPublishedCard(Map.of());
        mockMvc.perform(post("/api/v1/profiles/{id}/deactivate", inactiveProfile.profileId()).with(as(inactiveProfile.owner())));
        Fixture archived = fullProfileWithPublishedCard(Map.of());
        mockMvc.perform(post("/api/v1/cards/{id}/archive", archived.cardId()).with(as(archived.owner())));

        for (Fixture fixture : new Fixture[] {suspended, inactiveProfile, archived}) {
            for (String path : new String[] {"/api/v1/public/cards/{id}", "/api/v1/public/cards/{id}/vcard"}) {
                String body = mockMvc.perform(get(path, fixture.publicId()))
                        .andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.code").value("CARD_NOT_FOUND"))
                        .andReturn().getResponse().getContentAsString();
                assertThat(body).doesNotContain("Aïssatou", "Keblink");
            }
        }
    }
}
