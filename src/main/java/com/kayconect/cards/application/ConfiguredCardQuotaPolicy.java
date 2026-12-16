package com.kayconect.cards.application;

import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class ConfiguredCardQuotaPolicy implements CardQuotaPolicy {

    private final CardProperties properties;

    ConfiguredCardQuotaPolicy(CardProperties properties) {
        this.properties = properties;
    }

    @Override
    public int maxCards(UUID userId) {
        return properties.maxPerUser();
    }
}
