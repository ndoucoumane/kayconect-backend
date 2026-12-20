package com.kayconnect.profiles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.ApiIntegrationTest;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Outillage commun aux tests des profils : création via l'API, fichiers de test et lecture des
 * URLs pré-signées sur le vrai stockage MinIO.
 */
abstract class ProfileApiTestSupport extends ApiIntegrationTest {

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    protected ResultActions createProfileRequest(UserSummary owner, Map<String, ?> body) throws Exception {
        return mockMvc.perform(post("/api/v1/profiles").with(as(owner))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    protected JsonNode createProfile(UserSummary owner, Map<String, ?> extra) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("firstName", "Awa", "lastName", "Diop"));
        body.putAll(extra);
        return readJson(createProfileRequest(owner, body)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    protected UUID createProfileId(UserSummary owner) throws Exception {
        return UUID.fromString(createProfile(owner, Map.of()).get("id").asText());
    }

    protected static byte[] png() throws Exception {
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        image.setRGB(1, 1, 0x0A66C2);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    protected static byte[] pdf() {
        return ("%PDF-1.4\n1 0 obj << /Type /Catalog >> endobj\ntrailer << /Root 1 0 R >>\n%%EOF\n"
                + UUID.randomUUID()).getBytes(StandardCharsets.US_ASCII);
    }

    /** Lit une URL pré-signée comme le ferait un navigateur. */
    protected static HttpResponse<byte[]> fetch(String url) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
    }
}
