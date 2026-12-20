package com.kayconnect.publicpage.application;

import com.kayconnect.profiles.PublicProfile;
import ezvcard.VCard;
import ezvcard.VCardVersion;
import ezvcard.io.text.VCardWriter;
import ezvcard.parameter.AddressType;
import ezvcard.parameter.EmailType;
import ezvcard.parameter.ImageType;
import ezvcard.parameter.TelephoneType;
import ezvcard.property.Address;
import ezvcard.property.Organization;
import ezvcard.property.Photo;
import ezvcard.property.RawProperty;
import ezvcard.property.StructuredName;
import ezvcard.property.Url;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Génère la vCard (3.0, la version la mieux prise en charge par les carnets d'adresses iOS et
 * Android) à partir du profil public uniquement. L'échappement des valeurs est assuré par ez-vcard.
 */
@Component
public class VCardGenerator {

    static final String PRODUCT_ID = "-//KayConnect//Carte de visite numérique//FR";

    public byte[] generate(PublicProfile profile, String cardUrl, Optional<PublicProfile.Photo> photo) {
        VCard vcard = new VCard();
        StructuredName name = new StructuredName();
        name.setGiven(profile.firstName());
        name.setFamily(profile.lastName());
        vcard.setStructuredName(name);
        vcard.setFormattedName(profile.firstName() + " " + profile.lastName());

        if (profile.companyName() != null) {
            vcard.setOrganization(new Organization());
            vcard.getOrganization().getValues().add(profile.companyName());
        }
        if (profile.jobTitle() != null) {
            vcard.addTitle(profile.jobTitle());
        }
        if (profile.phone() != null) {
            vcard.addTelephoneNumber(profile.phone(), TelephoneType.CELL);
        }
        if (profile.whatsapp() != null && !profile.whatsapp().equals(profile.phone())) {
            vcard.addTelephoneNumber(profile.whatsapp(), TelephoneType.CELL, TelephoneType.get("WHATSAPP"));
        }
        if (profile.email() != null) {
            vcard.addEmail(profile.email(), EmailType.WORK);
        }
        if (profile.website() != null) {
            vcard.addUrl(url(profile.website(), "WORK"));
        }
        vcard.addUrl(url(cardUrl, "KayConnect"));
        if (profile.addressLine() != null || profile.city() != null || profile.countryCode() != null) {
            Address address = new Address();
            address.setStreetAddress(profile.addressLine());
            address.setLocality(profile.city());
            address.setCountry(countryName(profile.countryCode()));
            address.getTypes().add(AddressType.WORK);
            vcard.addAddress(address);
        }
        if (profile.bio() != null) {
            vcard.addNote(profile.bio());
        }
        for (PublicProfile.SocialLink social : profile.socialLinks()) {
            RawProperty property = vcard.addExtendedProperty("X-SOCIALPROFILE", social.url());
            property.getParameters().setType(social.platform().toLowerCase(Locale.ROOT));
        }
        photo.ifPresent(image -> vcard.addPhoto(new Photo(image.content(),
                "image/png".equals(image.contentType()) ? ImageType.PNG : ImageType.JPEG)));
        vcard.setProductId(PRODUCT_ID);

        return write(vcard).getBytes(StandardCharsets.UTF_8);
    }

    /** Écriture en vCard 3.0, sans ligne PRODID générée automatiquement (la nôtre est fournie). */
    private static String write(VCard vcard) {
        StringWriter output = new StringWriter();
        try (VCardWriter writer = new VCardWriter(output, VCardVersion.V3_0)) {
            writer.setAddProdId(false);
            writer.write(vcard);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return output.toString();
    }

    private static Url url(String value, String type) {
        Url url = new Url(value);
        url.setType(type);
        return url;
    }

    private static String countryName(String countryCode) {
        return countryCode == null ? null : Locale.of("", countryCode).getDisplayCountry(Locale.FRENCH);
    }
}
