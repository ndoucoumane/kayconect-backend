package com.kayconnect.publicpage;

import static org.assertj.core.api.Assertions.assertThat;

import com.kayconnect.profiles.PublicProfile;
import com.kayconnect.publicpage.application.VCardGenerator;
import ezvcard.VCard;
import ezvcard.VCardVersion;
import ezvcard.io.text.VCardReader;
import ezvcard.property.Telephone;
import ezvcard.property.Url;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class VCardGeneratorTests {

    private static final String CARD_URL = "https://kayconnect.com/p/bl3Ha5vWMjpZ";
    private final VCardGenerator generator = new VCardGenerator();

    @Test
    void containsThePublicContactDetails() {
        PublicProfile profile = profile("+221771234567", "+221781112233", "awa@keblink.sn", "Rue 10, Point E",
                "Vingt ans d'expérience; ventes, B2B.\nDakar et Thiès");

        VCard vcard = parse(generator.generate(profile, CARD_URL, Optional.empty()));

        assertThat(vcard.getVersion()).isEqualTo(VCardVersion.V3_0);
        assertThat(vcard.getFormattedName().getValue()).isEqualTo("Aïssatou N'Diaye");
        assertThat(vcard.getStructuredName().getGiven()).isEqualTo("Aïssatou");
        assertThat(vcard.getStructuredName().getFamily()).isEqualTo("N'Diaye");
        assertThat(vcard.getOrganization().getValues()).containsExactly("Keblink Digital, SARL");
        assertThat(vcard.getTitles().get(0).getValue()).isEqualTo("Directrice commerciale");
        assertThat(vcard.getTelephoneNumbers()).extracting(Telephone::getText)
                .containsExactly("+221771234567", "+221781112233");
        assertThat(vcard.getEmails().get(0).getValue()).isEqualTo("awa@keblink.sn");
        assertThat(vcard.getUrls()).extracting(Url::getValue).containsExactly("https://keblink.sn", CARD_URL);
        assertThat(vcard.getAddresses().get(0).getStreetAddress()).isEqualTo("Rue 10, Point E");
        assertThat(vcard.getAddresses().get(0).getLocality()).isEqualTo("Dakar");
        assertThat(vcard.getAddresses().get(0).getCountry()).isEqualTo("Sénégal");
        assertThat(vcard.getNotes().get(0).getValue()).isEqualTo("Vingt ans d'expérience; ventes, B2B.\nDakar et Thiès");
        assertThat(vcard.getExtendedProperties("X-SOCIALPROFILE")).hasSize(1);
        assertThat(vcard.getExtendedProperties("X-SOCIALPROFILE").get(0).getValue())
                .isEqualTo("https://www.linkedin.com/in/awa");
    }

    @Test
    void privateDetailsAreSimplyAbsent() {
        PublicProfile profile = profile(null, null, null, null, null);

        String text = new String(generator.generate(profile, CARD_URL, Optional.empty()), StandardCharsets.UTF_8);
        VCard vcard = parse(text.getBytes(StandardCharsets.UTF_8));

        assertThat(vcard.getTelephoneNumbers()).isEmpty();
        assertThat(vcard.getEmails()).isEmpty();
        assertThat(vcard.getNotes()).isEmpty();
        assertThat(vcard.getAddresses().get(0).getStreetAddress()).isNull();
        assertThat(text).doesNotContain("TEL").doesNotContain("EMAIL");
    }

    @Test
    void injectedLineBreaksCannotCreateExtraProperties() {
        PublicProfile profile = new PublicProfile("awa", "Awa\r\nTEL:+33600000000", "Diop\nEMAIL:pirate@evil.test",
                null, null, null, null, null, null, null, null, null, null, null, null, List.of(), List.of(), List.of());

        VCard vcard = parse(generator.generate(profile, CARD_URL, Optional.empty()));

        assertThat(vcard.getTelephoneNumbers()).isEmpty();
        assertThat(vcard.getEmails()).isEmpty();
        assertThat(vcard.getStructuredName().getGiven()).contains("TEL:+33600000000");
    }

    @Test
    void embedsThePhotoWhenProvided() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3};

        VCard vcard = parse(generator.generate(profile(null, null, null, null, null), CARD_URL,
                Optional.of(new PublicProfile.Photo(png, "image/png"))));

        assertThat(vcard.getPhotos()).hasSize(1);
        assertThat(vcard.getPhotos().get(0).getData()).isEqualTo(png);
    }

    private static PublicProfile profile(String phone, String whatsapp, String email, String addressLine, String bio) {
        return new PublicProfile("aissatou-n-diaye", "Aïssatou", "N'Diaye", "Directrice commerciale",
                "Keblink Digital, SARL", "Services numériques", bio, phone, whatsapp, email,
                email == null ? null : "https://keblink.sn", addressLine, "Dakar", "SN", null,
                List.of(new PublicProfile.SocialLink("LINKEDIN", "https://www.linkedin.com/in/awa")), List.of(), List.of());
    }

    static VCard parse(byte[] content) {
        try (VCardReader reader = new VCardReader(new String(content, StandardCharsets.UTF_8))) {
            List<VCard> cards = reader.readAll();
            assertThat(cards).hasSize(1);
            return cards.get(0);
        } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }
}
