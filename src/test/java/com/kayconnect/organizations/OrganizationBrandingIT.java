package com.kayconnect.organizations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Logo et design imposé : visibles sur la page publique des cartes d'entreprise.
 */
class OrganizationBrandingIT extends ApiIntegrationTest {

    private UserSummary owner;
    private UserSummary member;
    private UUID organizationId;

    @BeforeEach
    void createOrganization() throws Exception {
        owner = createActiveUser();
        member = createActiveUser();
        organizationId = createOrganization(owner);
        addMember(owner, organizationId, member, OrganizationRole.MEMBER);
    }

    @Test
    void logoIsUploadedAndServedTemporarily() throws Exception {
        byte[] logo = png();

        JsonNode organization = readJson(uploadLogo(owner, "logo.png", logo)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());

        HttpResponse<byte[]> download = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(organization.get("logoUrl").asText())).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertThat(download.body()).isEqualTo(logo);
        mockMvc.perform(get("/api/v1/organizations/{id}", organizationId).with(as(member)))
                .andExpect(jsonPath("$.logoUrl").exists());

        mockMvc.perform(delete("/api/v1/organizations/{id}/logo", organizationId).with(as(owner)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/organizations/{id}", organizationId).with(as(owner)))
                .andExpect(jsonPath("$.logoUrl").doesNotExist());
    }

    @Test
    void logoIsValidatedAndReservedToBrandManagers() throws Exception {
        uploadLogo(owner, "logo.svg", "<svg xmlns='http://www.w3.org/2000/svg'><script>alert(1)</script></svg>"
                        .getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));
        byte[] heavy = new byte[2 * 1024 * 1024 + 1];
        System.arraycopy(png(), 0, heavy, 0, 8);
        uploadLogo(owner, "lourd.png", heavy).andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"));
        uploadLogo(member, "logo.png", png()).andExpect(status().isForbidden());
    }

    @Test
    void companyDesignIsImposedOnCompanyCards() throws Exception {
        String profileId = readJson(mockMvc.perform(post("/api/v1/organizations/{id}/profiles", organizationId)
                        .with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "Moussa", "lastName", "Sow"))))
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        JsonNode card = readJson(mockMvc.perform(post("/api/v1/organizations/{id}/cards", organizationId)
                        .with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("profileId", profileId, "label", "Carte"))))
                .andReturn().getResponse().getContentAsString());
        mockMvc.perform(post("/api/v1/cards/{id}/publish", card.get("id").asText()).with(as(owner)));
        uploadLogo(owner, "logo.png", png());

        mockMvc.perform(put("/api/v1/organizations/{id}/design", organizationId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("templateKey", "kayconnect-nuit",
                                "overrides", Map.of("colors", Map.of("primary", "#E11D48"))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managedByOrganization").value(true));

        mockMvc.perform(get("/api/v1/public/cards/{id}", card.get("publicId").asText()))
                .andExpect(jsonPath("$.design.templateKey").value("kayconnect-nuit"))
                .andExpect(jsonPath("$.design.config.colors.primary").value("#E11D48"))
                .andExpect(jsonPath("$.organization.name").exists())
                .andExpect(jsonPath("$.organization.logoUrl").exists());
        mockMvc.perform(get("/api/v1/cards/{id}/design", card.get("id").asText()).with(as(owner)))
                .andExpect(jsonPath("$.managedByOrganization").value(true))
                .andExpect(jsonPath("$.templateKey").value("kayconnect-nuit"));
        mockMvc.perform(put("/api/v1/cards/{id}/design", card.get("id").asText()).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("templateKey", "kayconnect-classic"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DESIGN_MANAGED_BY_ORGANIZATION"));
        mockMvc.perform(put("/api/v1/organizations/{id}/design", organizationId).with(as(member))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("templateKey", "kayconnect-classic"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/organizations/{id}/design", organizationId).with(as(member)))
                .andExpect(jsonPath("$.templateKey").value("kayconnect-nuit"));
    }

    @Test
    void personalCardsAreNotAffectedByTheCompanyDesign() throws Exception {
        mockMvc.perform(put("/api/v1/organizations/{id}/design", organizationId).with(as(owner))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("templateKey", "kayconnect-nuit"))));
        String profileId = readJson(mockMvc.perform(post("/api/v1/profiles").with(as(member))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("firstName", "A", "lastName", "B", "organizationId", organizationId.toString()))))
                .andReturn().getResponse().getContentAsString()).get("id").asText();
        String cardId = readJson(mockMvc.perform(post("/api/v1/cards").with(as(member))
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("profileId", profileId, "label", "Perso"))))
                .andReturn().getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/v1/cards/{id}/design", cardId).with(as(member)))
                .andExpect(jsonPath("$.managedByOrganization").value(false))
                .andExpect(jsonPath("$.templateKey").value("kayconnect-classic"));
    }

    private ResultActions uploadLogo(UserSummary actor, String filename, byte[] content) throws Exception {
        return mockMvc.perform(multipart(HttpMethod.PUT, "/api/v1/organizations/{id}/logo", organizationId)
                .file(new MockMultipartFile("file", filename, "image/png", content)).with(as(actor)));
    }

    private static byte[] png() throws Exception {
        BufferedImage image = new BufferedImage(6, 6, BufferedImage.TYPE_INT_RGB);
        image.setRGB(2, 2, 0xE11D48);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
