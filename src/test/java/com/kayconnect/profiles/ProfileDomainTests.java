package com.kayconnect.profiles;

import static org.assertj.core.api.Assertions.assertThat;

import com.kayconnect.profiles.domain.ContactField;
import com.kayconnect.profiles.domain.ContactVisibility;
import com.kayconnect.profiles.domain.ProfessionalProfile;
import com.kayconnect.profiles.domain.ProfileDetails;
import com.kayconnect.common.text.PublicSlugs;
import com.kayconnect.profiles.domain.SocialPlatform;
import com.kayconnect.profiles.domain.Visibility;
import java.net.URI;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ProfileDomainTests {

    private static final ProfileDetails DETAILS = new ProfileDetails("Awa", "Diop", null, null, null, null,
            "+221771234567", null, null, null, "Rue 10", "Dakar", "SN");

    @Test
    void contactsArePublicByDefaultExceptPostalAddress() {
        ProfessionalProfile profile = new ProfessionalProfile(UUID.randomUUID(), null, "awa-diop", DETAILS, null);

        assertThat(profile.isPublic(ContactField.PHONE)).isTrue();
        assertThat(profile.isPublic(ContactField.EMAIL)).isTrue();
        assertThat(profile.isPublic(ContactField.ADDRESS)).isFalse();
    }

    @Test
    void missingVisibilityValuesFallBackToDefaults() {
        ContactVisibility partial = new ContactVisibility(Visibility.PRIVATE, null, null, null, Visibility.PUBLIC);
        ProfessionalProfile profile = new ProfessionalProfile(UUID.randomUUID(), null, "awa-diop", DETAILS, partial);

        assertThat(profile.isPublic(ContactField.PHONE)).isFalse();
        assertThat(profile.isPublic(ContactField.WHATSAPP)).isTrue();
        assertThat(profile.isPublic(ContactField.ADDRESS)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"awa-diop", "a1b", "keblink-digital-2026"})
    void acceptsValidSlugs(String slug) {
        assertThat(PublicSlugs.check(slug)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
        "ab,INVALID_FORMAT", "Awa-Diop,INVALID_FORMAT", "awa--diop,INVALID_FORMAT", "-awa,INVALID_FORMAT",
        "awa_diop,INVALID_FORMAT", "admin,RESERVED", "api,RESERVED", "login,RESERVED"
    })
    void rejectsInvalidOrReservedSlugs(String slug, PublicSlugs.Problem expected) {
        assertThat(PublicSlugs.check(slug)).contains(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "LINKEDIN,https://www.linkedin.com/in/awa,true",
        "LINKEDIN,https://linkedin.com.evil.test/in/awa,false",
        "LINKEDIN,https://evillinkedin.com/awa,false",
        "X,https://twitter.com/awa,true",
        "YOUTUBE,https://youtu.be/xyz,true",
        "GITHUB,https://gitlab.com/awa,false",
        "OTHER,https://mastodon.social/@awa,true"
    })
    void socialPlatformsOnlyAcceptTheirOwnDomains(SocialPlatform platform, String url, boolean accepted) {
        assertThat(platform.accepts(URI.create(url))).isEqualTo(accepted);
    }
}
