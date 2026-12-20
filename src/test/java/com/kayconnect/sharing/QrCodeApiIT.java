package com.kayconnect.sharing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class QrCodeApiIT extends SharingTestSupport {

    private UserSummary owner;
    private JsonNode card;
    private String cardId;

    @BeforeEach
    void createCard() throws Exception {
        owner = createActiveUser();
        card = createCard(owner, Map.of());
        cardId = card.get("id").asText();
    }

    @Test
    void qrCodeEncodesOnlyThePermanentUrlWithItsSource() throws Exception {
        String expectedUrl = "https://kayconnect.test/p/" + card.get("publicId").asText() + "?src=qr";

        mockMvc.perform(get("/api/v1/cards/{id}/qr-code", cardId).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.encodedUrl").value(expectedUrl))
                .andExpect(jsonPath("$.errorCorrection").value("H"))
                .andExpect(jsonPath("$.margin").value(4))
                .andExpect(jsonPath("$.foregroundColor").value("#000000"))
                .andExpect(jsonPath("$.backgroundColor").value("#FFFFFF"))
                .andExpect(jsonPath("$.renderVersion").value(1));

        byte[] png = mockMvc.perform(get("/api/v1/cards/{id}/qr-code.png", cardId).param("size", "600").with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"kayconnect-qr-" + card.get("publicId").asText() + "-v1.png\""))
                .andReturn().getResponse().getContentAsByteArray();
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        assertThat(image.getWidth()).isEqualTo(600);
        assertThat(QrCodeRendererTests.decode(image)).isEqualTo(expectedUrl).doesNotContain("Awa").doesNotContain("Diop");
    }

    @Test
    void svgIsAvailableForPrinting() throws Exception {
        String svg = new String(mockMvc.perform(get("/api/v1/cards/{id}/qr-code.svg", cardId).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/svg+xml"))
                .andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(svg).startsWith("<?xml").contains("<svg").contains("<path");
    }

    @Test
    void regenerationChangesTheRenderingButNeverTheUrl() throws Exception {
        String encodedUrl = readJson(mockMvc.perform(get("/api/v1/cards/{id}/qr-code", cardId).with(as(owner)))
                .andReturn().getResponse().getContentAsString()).get("encodedUrl").asText();

        regenerate(Map.of("errorCorrection", "Q", "margin", 2, "foregroundColor", "#0a2540", "backgroundColor", "#F5F7FA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.renderVersion").value(2))
                .andExpect(jsonPath("$.foregroundColor").value("#0A2540"))
                .andExpect(jsonPath("$.encodedUrl").value(encodedUrl))
                .andExpect(jsonPath("$.regeneratedAt").exists());
        regenerate(Map.of("errorCorrection", "H", "margin", 4, "foregroundColor", "#000000", "backgroundColor", "#FFFFFF"))
                .andExpect(jsonPath("$.renderVersion").value(3));

        byte[] png = mockMvc.perform(get("/api/v1/cards/{id}/qr-code.png", cardId).param("size", "300").with(as(owner)))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("-v3.png")))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(QrCodeRendererTests.decode(ImageIO.read(new ByteArrayInputStream(png)))).isEqualTo(encodedUrl);
    }

    @Test
    void unreadableRenderingsAreRejected() throws Exception {
        regenerate(Map.of("errorCorrection", "H", "margin", 4, "foregroundColor", "#FFFFFF", "backgroundColor", "#000000"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("QR_COLORS_INVERTED"));
        regenerate(Map.of("errorCorrection", "H", "margin", 4, "foregroundColor", "#888888", "backgroundColor", "#AAAAAA"))
                .andExpect(jsonPath("$.code").value("QR_CONTRAST_TOO_LOW"));
        regenerate(Map.of("errorCorrection", "Z", "margin", 0, "foregroundColor", "black", "backgroundColor", "#FFF"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/cards/{id}/qr-code.png", cardId).param("size", "64").with(as(owner)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("QR_SIZE_OUT_OF_RANGE"));
        mockMvc.perform(get("/api/v1/cards/{id}/qr-code", cardId).with(as(owner)))
                .andExpect(jsonPath("$.renderVersion").value(1));
    }

    @Test
    void archivedCardNoLongerProvidesAPrintableQrCode() throws Exception {
        mockMvc.perform(post("/api/v1/cards/{id}/archive", cardId).with(as(owner))).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/cards/{id}/qr-code.png", cardId).with(as(owner)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CARD_ARCHIVED"));
        mockMvc.perform(get("/api/v1/cards/{id}/qr-code.svg", cardId).with(as(owner)))
                .andExpect(status().isUnprocessableEntity());
        regenerate(Map.of("errorCorrection", "H", "margin", 4, "foregroundColor", "#000000", "backgroundColor", "#FFFFFF"))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/api/v1/cards/{id}/qr-code", cardId).with(as(owner))).andExpect(status().isOk());
    }

    @Test
    void qrCodeOfAnotherUsersCardIsInaccessible() throws Exception {
        UserSummary intruder = createActiveUser();
        for (String path : new String[] {"/qr-code", "/qr-code.png", "/qr-code.svg", "/scan-stats"}) {
            mockMvc.perform(get("/api/v1/cards/{id}" + path, cardId).with(as(intruder)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("CARD_NOT_FOUND"));
        }
        mockMvc.perform(put("/api/v1/cards/{id}/qr-code", cardId).with(as(intruder)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("errorCorrection", "L", "margin", 1, "foregroundColor", "#000000",
                                "backgroundColor", "#FFFFFF"))))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/cards/{id}/qr-code.png", cardId)).andExpect(status().isUnauthorized());
    }

    private ResultActions regenerate(Map<String, ?> body) throws Exception {
        return mockMvc.perform(put("/api/v1/cards/{id}/qr-code", cardId).with(as(owner))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }
}
