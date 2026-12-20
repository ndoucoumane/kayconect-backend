package com.kayconnect.publicpage;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.imageio.ImageIO;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Prépare un profil complet (informations publiques et privées) et une carte publiée.
 */
abstract class PublicPageTestSupport extends ApiIntegrationTest {

    protected record Fixture(UserSummary owner, String profileId, String cardId, String publicId) {
    }

    protected Fixture fullProfileWithPublishedCard(Map<String, ?> visibility) throws Exception {
        UserSummary owner = createActiveUser();
        Map<String, Object> body = new HashMap<>();
        body.put("firstName", "Aïssatou");
        body.put("lastName", "N'Diaye");
        body.put("jobTitle", "Directrice commerciale");
        body.put("companyName", "Keblink Digital");
        body.put("industry", "Services numériques");
        body.put("bio", "Vingt ans d'expérience dans la vente B2B.");
        body.put("phone", "+221771234567");
        body.put("whatsapp", "+221781112233");
        body.put("professionalEmail", "awa@keblink.sn");
        body.put("website", "https://keblink.sn");
        body.put("addressLine", "Rue 10, Point E");
        body.put("city", "Dakar");
        body.put("countryCode", "SN");
        body.put("contactVisibility", visibility);
        String profileId = readJson(mockMvc.perform(post("/api/v1/profiles").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(put("/api/v1/profiles/{id}/social-links", profileId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("socialLinks", List.of(
                                Map.of("platform", "LINKEDIN", "url", "https://www.linkedin.com/in/awa"),
                                Map.of("platform", "INSTAGRAM", "url", "https://instagram.com/awa-privee",
                                        "visibility", "PRIVATE"))))))
                .andExpect(status().isOk());
        addLink(owner, profileId, Map.of("type", "PORTFOLIO", "label", "Refonte Keblink", "url", "https://keblink.sn/refonte"));
        addLink(owner, profileId, Map.of("type", "LINK", "label", "Agenda privé", "url", "https://cal.test/prive",
                "visibility", "PRIVATE"));
        upload(owner, profileId, "plaquette.pdf", "PUBLIC");
        upload(owner, profileId, "tarifs-internes.pdf", "PRIVATE");

        JsonNode card = readJson(mockMvc.perform(post("/api/v1/cards").with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("profileId", profileId, "label", "Carte interne", "headline", "Solutions digitales"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        mockMvc.perform(post("/api/v1/cards/{id}/publish", card.get("id").asText()).with(as(owner)))
                .andExpect(status().isOk());
        return new Fixture(owner, profileId, card.get("id").asText(), card.get("publicId").asText());
    }

    protected void uploadPhoto(Fixture fixture, String filename, byte[] content) throws Exception {
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/v1/profiles/{id}/photo", fixture.profileId())
                        .file(new MockMultipartFile("file", filename, "image/png", content)).with(as(fixture.owner())))
                .andExpect(status().isOk());
    }

    protected static byte[] png(int size, boolean noisy) throws Exception {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(42);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                image.setRGB(x, y, noisy ? random.nextInt() : 0x0A66C2);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private void addLink(UserSummary owner, String profileId, Map<String, ?> body) throws Exception {
        mockMvc.perform(post("/api/v1/profiles/{id}/links", profileId).with(as(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isCreated());
    }

    private void upload(UserSummary owner, String profileId, String filename, String visibility) throws Exception {
        mockMvc.perform(multipart("/api/v1/profiles/{id}/documents", profileId)
                        .file(new MockMultipartFile("file", filename, "application/pdf",
                                ("%PDF-1.4\n" + filename + "\n%%EOF").getBytes(StandardCharsets.US_ASCII)))
                        .param("visibility", visibility)
                        .with(as(owner)))
                .andExpect(status().isCreated());
    }
}
