package com.kayconnect.analytics.domain;

import java.util.List;
import java.util.Locale;

/**
 * Catégorie d'appareil déduite du user-agent (le user-agent lui-même n'est pas conservé).
 */
public enum DeviceType {
    MOBILE,
    TABLET,
    DESKTOP,
    /** Robot, y compris les générateurs d'aperçu de liens (WhatsApp, Facebook, Slack...). */
    BOT,
    UNKNOWN;

    private static final List<String> BOT_MARKERS = List.of(
            "bot", "crawler", "spider", "preview", "facebookexternalhit", "whatsapp", "slack", "telegram",
            "discord", "linkedin", "skype", "curl", "wget", "python-requests", "headless", "lighthouse");

    public static DeviceType fromUserAgent(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return UNKNOWN;
        }
        String agent = userAgent.toLowerCase(Locale.ROOT);
        if (BOT_MARKERS.stream().anyMatch(agent::contains)) {
            return BOT;
        }
        if (agent.contains("ipad") || agent.contains("tablet") || (agent.contains("android") && !agent.contains("mobile"))) {
            return TABLET;
        }
        if (agent.contains("mobi") || agent.contains("iphone") || agent.contains("android")) {
            return MOBILE;
        }
        if (agent.contains("windows") || agent.contains("macintosh") || agent.contains("x11") || agent.contains("cros")) {
            return DESKTOP;
        }
        return UNKNOWN;
    }
}
