package com.kayconnect.contacts.application;

import com.kayconnect.contacts.domain.Contact;
import ezvcard.VCard;
import ezvcard.VCardVersion;
import ezvcard.io.text.VCardWriter;
import ezvcard.parameter.EmailType;
import ezvcard.parameter.TelephoneType;
import ezvcard.property.Address;
import ezvcard.property.Categories;
import ezvcard.property.Organization;
import ezvcard.property.StructuredName;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

/**
 * Export des contacts visibles par l'utilisateur courant, en CSV (tableurs, CRM) et en vCard
 * (carnets d'adresses).
 */
@Service
public class ContactExportService {

    private static final char SEPARATOR = ';';
    private static final String BOM = "﻿";
    private static final List<String> HEADERS = List.of("Prénom", "Nom", "Entreprise", "Fonction", "Email",
            "Téléphone", "Site", "Ville", "Pays", "Catégorie", "Statut", "Tags", "Source", "Rencontré le", "Lieu",
            "Consentement", "Consentement marketing", "Créé le");

    private final ContactService contactService;

    ContactExportService(ContactService contactService) {
        this.contactService = contactService;
    }

    /** CSV UTF-8 (avec BOM) séparé par « ; », lisible directement par Excel en français. */
    public byte[] csv(UUID organizationId) {
        StringBuilder csv = new StringBuilder(BOM).append(line(HEADERS));
        for (ContactView view : contactService.exportAll(organizationId)) {
            Contact c = view.contact();
            csv.append(line(Stream.of(c.getFirstName(), c.getLastName(), c.getCompany(), c.getJobTitle(), c.getEmail(),
                    c.getPhone(), c.getWebsite(), c.getCity(), c.getCountryCode(), c.getCategory().name(),
                    c.getLeadStatus().name(), String.join(", ", view.tags()), c.getSource().name(),
                    c.getMetOn() == null ? null : c.getMetOn().toString(), c.getMetLocation(),
                    c.getConsentGivenAt() == null ? "non" : "oui (" + c.getConsentOrigin().name().toLowerCase(Locale.ROOT) + ")",
                    c.isMarketingConsent() ? "oui" : "non", c.getCreatedAt().toString()).toList()));
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] vCards(UUID organizationId) {
        StringWriter output = new StringWriter();
        try (VCardWriter writer = new VCardWriter(output, VCardVersion.V3_0)) {
            writer.setAddProdId(false);
            for (ContactView view : contactService.exportAll(organizationId)) {
                writer.write(vCard(view));
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return output.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static VCard vCard(ContactView view) {
        Contact c = view.contact();
        VCard vcard = new VCard();
        StructuredName name = new StructuredName();
        name.setGiven(c.getFirstName());
        name.setFamily(c.getLastName());
        vcard.setStructuredName(name);
        String fullName = Stream.of(c.getFirstName(), c.getLastName()).filter(part -> part != null)
                .collect(Collectors.joining(" "));
        vcard.setFormattedName(fullName.isEmpty() ? c.getCompany() : fullName);
        if (c.getCompany() != null) {
            Organization organization = new Organization();
            organization.getValues().add(c.getCompany());
            vcard.setOrganization(organization);
        }
        if (c.getJobTitle() != null) {
            vcard.addTitle(c.getJobTitle());
        }
        if (c.getEmail() != null) {
            vcard.addEmail(c.getEmail(), EmailType.WORK);
        }
        if (c.getPhone() != null) {
            vcard.addTelephoneNumber(c.getPhone(), TelephoneType.CELL);
        }
        if (c.getWebsite() != null) {
            vcard.addUrl(c.getWebsite());
        }
        if (c.getCity() != null || c.getCountryCode() != null) {
            Address address = new Address();
            address.setLocality(c.getCity());
            address.setCountry(c.getCountryCode() == null ? null
                    : Locale.of("", c.getCountryCode()).getDisplayCountry(Locale.FRENCH));
            vcard.addAddress(address);
        }
        if (!view.tags().isEmpty()) {
            Categories categories = new Categories();
            categories.getValues().addAll(view.tags());
            vcard.setCategories(categories);
        }
        return vcard;
    }

    private static String line(List<String> values) {
        return values.stream().map(ContactExportService::cell).collect(Collectors.joining(String.valueOf(SEPARATOR))) + "\r\n";
    }

    /**
     * Cellule CSV : guillemets échappés, et neutralisation des formules (une valeur commençant par
     * {@code = + - @} ou une tabulation serait exécutée par un tableur : injection CSV).
     */
    static String cell(String value) {
        if (value == null) {
            return "";
        }
        String safe = value;
        if (!safe.isEmpty() && "=+-@\t\r".indexOf(safe.charAt(0)) >= 0) {
            safe = "'" + safe;
        }
        boolean quote = safe.indexOf(SEPARATOR) >= 0 || safe.indexOf('"') >= 0 || safe.indexOf('\n') >= 0
                || safe.indexOf('\r') >= 0 || !safe.equals(value);
        return quote ? "\"" + safe.replace("\"", "\"\"") + "\"" : safe;
    }
}
