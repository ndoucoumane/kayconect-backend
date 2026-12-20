package com.kayconnect.publicpage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ezvcard.VCard;
import ezvcard.property.Telephone;
import ezvcard.property.Url;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

class VCardDownloadIT extends PublicPageTestSupport {

    @Test
    void downloadsAValidVCardWithPublicDetailsAndPhoto() throws Exception {
        Fixture fixture = fullProfileWithPublishedCard(Map.of());
        byte[] photo = png(8, false);
        uploadPhoto(fixture, "photo.png", photo);

        byte[] content = mockMvc.perform(get("/api/v1/public/cards/{id}/vcard", fixture.publicId()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/vcard;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.matchesPattern(
                        "attachment; filename=\"aissatou-n-diaye(-[a-z0-9]{6})?\\.vcf\"")))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse().getContentAsByteArray();

        String text = new String(content, StandardCharsets.UTF_8);
        assertThat(text).startsWith("BEGIN:VCARD\r\nVERSION:3.0\r\n").endsWith("END:VCARD\r\n");
        VCard vcard = VCardGeneratorTests.parse(content);
        assertThat(vcard.getFormattedName().getValue()).isEqualTo("Aïssatou N'Diaye");
        assertThat(vcard.getOrganization().getValues()).containsExactly("Keblink Digital");
        assertThat(vcard.getTelephoneNumbers()).extracting(Telephone::getText)
                .containsExactly("+221771234567", "+221781112233");
        assertThat(vcard.getEmails().get(0).getValue()).isEqualTo("awa@keblink.sn");
        assertThat(vcard.getUrls()).extracting(Url::getValue)
                .contains("https://kayconnect.test/p/" + fixture.publicId());
        assertThat(vcard.getAddresses().get(0).getStreetAddress()).isNull();
        assertThat(vcard.getAddresses().get(0).getCountry()).isEqualTo("Sénégal");
        assertThat(vcard.getPhotos()).hasSize(1);
        assertThat(vcard.getPhotos().get(0).getData()).isEqualTo(photo);
        assertThat(text).doesNotContain("instagram").doesNotContain(fixture.owner().email());
    }

    @Test
    void privateContactDetailsAreLeftOut() throws Exception {
        Fixture fixture = fullProfileWithPublishedCard(Map.of("phone", "PRIVATE", "whatsapp", "PRIVATE", "email", "PRIVATE"));

        String text = mockMvc.perform(get("/api/v1/public/cards/{id}/vcard", fixture.publicId()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(text).doesNotContain("TEL").doesNotContain("EMAIL").doesNotContain("771234567");
    }

    @Test
    void photoIsLeftOutWhenTooLargeOrInAnUnsupportedFormat() throws Exception {
        Fixture large = fullProfileWithPublishedCard(Map.of());
        byte[] heavyPng = png(700, true);
        assertThat(heavyPng.length).isGreaterThan(1024 * 1024);
        uploadPhoto(large, "lourde.png", heavyPng);

        Fixture webp = fullProfileWithPublishedCard(Map.of());
        uploadPhoto(webp, "photo.webp", "RIFF\0\0\0\0WEBPVP8 fake".getBytes(StandardCharsets.ISO_8859_1));

        for (Fixture fixture : new Fixture[] {large, webp}) {
            VCard vcard = VCardGeneratorTests.parse(mockMvc.perform(get("/api/v1/public/cards/{id}/vcard", fixture.publicId()))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsByteArray());
            assertThat(vcard.getPhotos()).isEmpty();
            assertThat(vcard.getFormattedName().getValue()).isEqualTo("Aïssatou N'Diaye");
        }
    }
}
