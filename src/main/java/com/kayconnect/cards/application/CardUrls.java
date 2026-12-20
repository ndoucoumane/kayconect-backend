package com.kayconnect.cards.application;

import org.springframework.stereotype.Component;

/**
 * Construction des URLs publiques. {@code /p/{publicId}} est la seule URL à encoder dans un QR Code
 * ou une puce NFC : elle ne change jamais.
 */
@Component
public class CardUrls {

    private final String baseUrl;

    CardUrls(PublicUrlProperties properties) {
        String base = properties.baseUrl();
        this.baseUrl = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }

    public String permanentUrl(String publicId) {
        return baseUrl + "/p/" + publicId;
    }

    public String aliasUrl(String alias) {
        return alias == null ? null : baseUrl + "/c/" + alias;
    }
}
