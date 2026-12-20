package com.kayconnect.publicpage.web;

import com.kayconnect.design.config.DesignConfig;
import com.kayconnect.profiles.PublicProfile;
import com.kayconnect.publicpage.application.ContactActions;
import com.kayconnect.publicpage.application.PublicCardPage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Contenu public d'une carte : uniquement les informations publiées par son propriétaire.
 */
public record PublicCardPageResponse(
        String publicId,
        @Schema(description = "URL permanente (QR Code, NFC, partage)") String permanentUrl,
        String alias,
        String aliasUrl,
        String headline,
        Profile profile,
        Actions actions,
        @Schema(description = "Design effectif de la carte (modèle et personnalisations)") Design design,
        @Schema(description = "Carte d'entreprise : identité de l'organisation") Organization organization) {

    public record Organization(String name, @Schema(description = "URL temporaire (1 h)") String logoUrl,
            String brandColor) {
    }

    public record Design(String templateKey, int templateVersion, DesignConfig config) {
    }

    public record Profile(
            String slug,
            String firstName,
            String lastName,
            String fullName,
            String jobTitle,
            String companyName,
            String industry,
            String bio,
            @Schema(description = "Absent si privé") String phone,
            @Schema(description = "Absent si privé") String whatsapp,
            @Schema(description = "Absent si privé") String email,
            @Schema(description = "Absent si privé") String website,
            Address address,
            @Schema(description = "URL temporaire (1 h)") String photoUrl,
            List<SocialLink> socialLinks,
            List<Link> links,
            List<Document> documents) {
    }

    public record Address(@Schema(description = "Absent si privé") String line, String city, String countryCode) {
    }

    public record SocialLink(String platform, String url) {
    }

    public record Link(String type, String label, String url, String description) {
    }

    public record Document(String title, String contentType, long sizeBytes,
            @Schema(description = "URL de téléchargement temporaire (1 h)") String url) {
    }

    public record Actions(
            @Schema(example = "tel:+221771234567") String call,
            @Schema(example = "https://wa.me/221771234567") String whatsapp,
            @Schema(example = "mailto:awa@keblink.sn") String email,
            String website,
            @Schema(description = "Téléchargement de la fiche contact (.vcf)") String vcard,
            @Schema(description = "URL à partager") String share) {
    }

    static PublicCardPageResponse from(PublicCardPage page) {
        PublicProfile profile = page.profile();
        ContactActions actions = page.actions();
        Address address = profile.addressLine() == null && profile.city() == null && profile.countryCode() == null
                ? null
                : new Address(profile.addressLine(), profile.city(), profile.countryCode());
        return new PublicCardPageResponse(
                page.publicId(),
                page.permanentUrl(),
                page.alias(),
                page.aliasUrl(),
                page.headline(),
                new Profile(
                        profile.slug(),
                        profile.firstName(),
                        profile.lastName(),
                        profile.firstName() + " " + profile.lastName(),
                        profile.jobTitle(),
                        profile.companyName(),
                        profile.industry(),
                        profile.bio(),
                        profile.phone(),
                        profile.whatsapp(),
                        profile.email(),
                        profile.website(),
                        address,
                        profile.photoUrl(),
                        profile.socialLinks().stream().map(link -> new SocialLink(link.platform(), link.url())).toList(),
                        profile.links().stream()
                                .map(link -> new Link(link.type(), link.label(), link.url(), link.description())).toList(),
                        profile.documents().stream()
                                .map(doc -> new Document(doc.title(), doc.contentType(), doc.sizeBytes(), doc.url())).toList()),
                new Actions(actions.call(), actions.whatsapp(), actions.email(), actions.website(), actions.vcard(),
                        actions.share()),
                new Design(page.design().templateKey(), page.design().templateVersion(), page.design().config()),
                page.organization() == null ? null : new Organization(page.organization().name(),
                        page.organization().logoUrl(), page.organization().brandColor()));
    }
}
